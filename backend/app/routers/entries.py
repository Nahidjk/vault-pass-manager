import uuid
from datetime import datetime, timedelta, timezone
from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy.orm import Session

from app.config import get_settings
from app.database import get_db
from app.models import Entry
from app.schemas import EntryCreate, EntryResponse, EntryUpdate
from app.security import AuthContext, get_current_auth, require_write_scope

router = APIRouter(prefix="/entries", tags=["entries"])


def _utcnow() -> datetime:
    return datetime.now(timezone.utc)


def _purge_expired_trash(db: Session, user_id: str) -> None:
    settings = get_settings()
    cutoff = _utcnow() - timedelta(days=settings.TRASH_RETENTION_DAYS)
    db.query(Entry).filter(
        Entry.user_id == user_id,
        Entry.deleted.is_(True),
        Entry.deleted_at.isnot(None),
        Entry.deleted_at < cutoff,
    ).delete(synchronize_session=False)
    db.commit()


@router.get("", response_model=list[EntryResponse])
def list_entries(
    since: Optional[datetime] = Query(default=None),
    auth: AuthContext = Depends(get_current_auth),
    db: Session = Depends(get_db),
):
    _purge_expired_trash(db, auth.user.id)

    query = db.query(Entry).filter(Entry.user_id == auth.user.id)
    if since is not None:
        since_utc = since if since.tzinfo else since.replace(tzinfo=timezone.utc)
        query = query.filter(Entry.updated_at > since_utc)
    else:
        # Full fetch: return non-deleted + recently deleted (within 30 days) for Trash
        pass

    return query.order_by(Entry.updated_at.desc()).all()


@router.post("", response_model=EntryResponse, status_code=status.HTTP_201_CREATED)
def create_entry(
    payload: EntryCreate,
    auth: AuthContext = Depends(require_write_scope),
    db: Session = Depends(get_db),
):
    entry_id = payload.id or str(uuid.uuid4())
    existing = db.query(Entry).filter(Entry.id == entry_id).first()
    if existing:
        if existing.user_id != auth.user.id:
            raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Entry ID conflict")
        # Idempotent upsert if same user syncs an already-created entry
        now = payload.updated_at or _utcnow()
        existing.type = payload.type
        existing.ciphertext = payload.ciphertext
        existing.nonce = payload.nonce
        existing.updated_at = now
        db.commit()
        db.refresh(existing)
        return existing

    entry = Entry(
        id=entry_id,
        user_id=auth.user.id,
        type=payload.type,
        ciphertext=payload.ciphertext,
        nonce=payload.nonce,
        updated_at=payload.updated_at or _utcnow(),
        deleted=False,
        deleted_at=None,
    )
    db.add(entry)
    db.commit()
    db.refresh(entry)
    return entry


@router.put("/{entry_id}", response_model=EntryResponse)
def update_entry(
    entry_id: str,
    payload: EntryUpdate,
    auth: AuthContext = Depends(require_write_scope),
    db: Session = Depends(get_db),
):
    entry = db.query(Entry).filter(Entry.id == entry_id, Entry.user_id == auth.user.id).first()
    if not entry:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Entry not found")

    now = payload.updated_at or _utcnow()
    if payload.type is not None:
        entry.type = payload.type
    entry.ciphertext = payload.ciphertext
    entry.nonce = payload.nonce
    entry.updated_at = now
    db.commit()
    db.refresh(entry)
    return entry


@router.delete("/{entry_id}", response_model=EntryResponse)
def soft_delete_entry(
    entry_id: str,
    auth: AuthContext = Depends(require_write_scope),
    db: Session = Depends(get_db),
):
    entry = db.query(Entry).filter(Entry.id == entry_id, Entry.user_id == auth.user.id).first()
    if not entry:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Entry not found")

    now = _utcnow()
    entry.deleted = True
    entry.deleted_at = now
    entry.updated_at = now
    db.commit()
    db.refresh(entry)
    return entry


@router.post("/{entry_id}/restore", response_model=EntryResponse)
def restore_entry(
    entry_id: str,
    auth: AuthContext = Depends(require_write_scope),
    db: Session = Depends(get_db),
):
    _purge_expired_trash(db, auth.user.id)

    entry = db.query(Entry).filter(Entry.id == entry_id, Entry.user_id == auth.user.id).first()
    if not entry:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Entry not found or expired")

    now = _utcnow()
    entry.deleted = False
    entry.deleted_at = None
    entry.updated_at = now
    db.commit()
    db.refresh(entry)
    return entry
