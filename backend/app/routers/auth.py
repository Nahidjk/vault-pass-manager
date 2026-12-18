from fastapi import APIRouter, Depends, HTTPException, Query, Request, status
from sqlalchemy.orm import Session

from app.config import get_settings
from app.database import get_db
from app.models import Activity, User
from app.schemas import (
    ChangePasswordRequest,
    LoginRequest,
    RegisterRequest,
    SaltResponse,
    TokenResponse,
)
from app.security import (
    AuthContext,
    create_access_token,
    deterministic_fake_salt,
    hash_auth_key,
    login_rate_limiter,
    require_write_scope,
    verify_auth_key,
)

router = APIRouter(tags=["auth"])


def _client_ip(request: Request) -> str:
    forwarded = request.headers.get("x-forwarded-for")
    if forwarded:
        return forwarded.split(",")[0].strip()[:64]
    if request.client:
        return request.client.host[:64]
    return "unknown"


@router.get("/auth/salt", response_model=SaltResponse)
def get_kdf_salt(email: str = Query(min_length=3, max_length=320), db: Session = Depends(get_db)):
    normalized = email.strip().lower()
    user = db.query(User).filter(User.email == normalized).first()
    if user:
        return SaltResponse(kdf_salt=user.kdf_salt)
    return SaltResponse(kdf_salt=deterministic_fake_salt(normalized))


@router.post("/register", response_model=TokenResponse, status_code=status.HTTP_201_CREATED)
def register(payload: RegisterRequest, request: Request, db: Session = Depends(get_db)):
    existing = db.query(User).filter(User.email == payload.email).first()
    if existing:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="An account with this email already exists",
        )

    user = User(
        email=payload.email,
        kdf_salt=payload.kdf_salt,
        auth_hash=hash_auth_key(payload.auth_key),
    )
    db.add(user)
    db.flush()

    activity = Activity(
        user_id=user.id,
        client="app",
        device="Registration",
        ip=_client_ip(request),
    )
    db.add(activity)
    db.commit()

    token, scope, expires_in = create_access_token(user.id, "app")
    return TokenResponse(access_token=token, scope=scope, expires_in=expires_in)


@router.post("/login", response_model=TokenResponse)
def login(payload: LoginRequest, request: Request, db: Session = Depends(get_db)):
    settings = get_settings()
    ip = _client_ip(request)
    rate_key = f"{ip}:{payload.email}"

    allowed = login_rate_limiter.check_and_record(
        rate_key,
        max_attempts=settings.LOGIN_RATE_LIMIT_MAX_ATTEMPTS,
        window_seconds=settings.LOGIN_RATE_LIMIT_WINDOW_SECONDS,
    )
    if not allowed:
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many login attempts. Please try again later.",
        )

    user = db.query(User).filter(User.email == payload.email).first()
    if not user or not verify_auth_key(user.auth_hash, payload.auth_key):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid email or master password",
        )

    login_rate_limiter.reset(rate_key)

    activity = Activity(
        user_id=user.id,
        client=payload.client,
        device=payload.device[:256],
        ip=ip,
    )
    db.add(activity)
    db.commit()

    token, scope, expires_in = create_access_token(user.id, payload.client)
    return TokenResponse(access_token=token, scope=scope, expires_in=expires_in)


@router.post("/auth/change-password", status_code=status.HTTP_204_NO_CONTENT)
def change_password(
    payload: ChangePasswordRequest,
    auth: AuthContext = Depends(require_write_scope),
    db: Session = Depends(get_db),
):
    auth.user.kdf_salt = payload.new_kdf_salt
    auth.user.auth_hash = hash_auth_key(payload.new_auth_key)
    db.add(auth.user)
    db.commit()
    return None
