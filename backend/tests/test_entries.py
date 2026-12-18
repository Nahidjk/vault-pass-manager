import base64
import os
from datetime import datetime, timedelta, timezone

from app.crypto_utils import derive_keys
from app.database import SessionLocal
from app.models import Entry


def _setup_user(client):
    salt = os.urandom(16)
    salt_b64 = base64.b64encode(salt).decode("ascii")
    _, auth_key = derive_keys("MasterPassword!2026", salt)
    auth_key_b64 = base64.b64encode(auth_key).decode("ascii")
    res = client.post(
        "/register",
        json={"email": "trash@example.com", "kdf_salt": salt_b64, "auth_key": auth_key_b64},
    )
    assert res.status_code == 201
    return {"Authorization": f"Bearer {res.json()['access_token']}"}


def test_soft_delete_and_restore(client):
    headers = _setup_user(client)

    created = client.post(
        "/entries",
        headers=headers,
        json={"type": "login", "ciphertext": "Y2lwaGVydGV4dA==", "nonce": "MTIzNDU2Nzg5MDEy"},
    )
    assert created.status_code == 201
    entry_id = created.json()["id"]
    assert created.json()["deleted"] is False

    # Soft delete moves to Trash
    deleted = client.delete(f"/entries/{entry_id}", headers=headers)
    assert deleted.status_code == 200
    assert deleted.json()["deleted"] is True
    assert deleted.json()["deleted_at"] is not None

    # Restore brings it back
    restored = client.post(f"/entries/{entry_id}/restore", headers=headers)
    assert restored.status_code == 200
    assert restored.json()["deleted"] is False
    assert restored.json()["deleted_at"] is None


def test_expired_trash_auto_purged_after_30_days(client):
    headers = _setup_user(client)

    created = client.post(
        "/entries",
        headers=headers,
        json={"type": "note", "ciphertext": "c2VjcmV0LW5vdGU=", "nonce": "MTIzNDU2Nzg5MDEy"},
    )
    entry_id = created.json()["id"]
    client.delete(f"/entries/{entry_id}", headers=headers)

    # Simulate entry deleted 31 days ago
    db = SessionLocal()
    try:
        entry = db.query(Entry).filter(Entry.id == entry_id).first()
        entry.deleted_at = datetime.now(timezone.utc) - timedelta(days=31)
        db.commit()
    finally:
        db.close()

    # Listing entries triggers auto-purge
    listing = client.get("/entries", headers=headers)
    assert listing.status_code == 200
    assert all(e["id"] != entry_id for e in listing.json())

    # Attempting to restore expired entry returns 404
    restore_res = client.post(f"/entries/{entry_id}/restore", headers=headers)
    assert restore_res.status_code == 404


def test_incremental_sync_since_and_activity(client):
    headers = _setup_user(client)

    t0 = datetime.now(timezone.utc) - timedelta(seconds=5)
    c1 = client.post(
        "/entries",
        headers=headers,
        json={"type": "login", "ciphertext": "b25l", "nonce": "MTIzNDU2Nzg5MDEy"},
    )
    assert c1.status_code == 201

    res_all = client.get("/entries", headers=headers, params={"since": t0.isoformat()})
    assert res_all.status_code == 200
    assert len(res_all.json()) == 1

    future = (datetime.now(timezone.utc) + timedelta(minutes=1)).isoformat()
    res_none = client.get("/entries", headers=headers, params={"since": future})
    assert res_none.status_code == 200
    assert len(res_none.json()) == 0

    act = client.get("/activity", headers=headers)
    assert act.status_code == 200
    assert len(act.json()) >= 1
