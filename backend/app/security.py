import base64
import hashlib
import hmac
import threading
import time
from collections import defaultdict, deque
from datetime import datetime, timedelta, timezone
from typing import Literal

import jwt
from argon2 import PasswordHasher
from argon2.exceptions import VerifyMismatchError, VerificationError, InvalidHashError
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from app.config import get_settings
from app.database import get_db
from app.models import User

password_hasher = PasswordHasher(
    time_cost=2,
    memory_cost=65536,
    parallelism=1,
    hash_len=32,
    salt_len=16,
)

bearer_scheme = HTTPBearer(auto_error=False)


def hash_auth_key(auth_key: str) -> str:
    """Re-hash the client-derived auth_key with Argon2id before storing."""
    return password_hasher.hash(auth_key)


def verify_auth_key(stored_hash: str, provided_auth_key: str) -> bool:
    """Constant-time verification of client auth_key against stored Argon2id hash."""
    try:
        return password_hasher.verify(stored_hash, provided_auth_key)
    except (VerifyMismatchError, VerificationError, InvalidHashError):
        return False


def constant_time_equals(a: str, b: str) -> bool:
    return hmac.compare_digest(a.encode("utf-8"), b.encode("utf-8"))


def deterministic_fake_salt(email: str) -> str:
    """Return a deterministic 16-byte base64 salt for unknown emails to prevent user enumeration."""
    settings = get_settings()
    digest = hmac.new(
        settings.SALT_HMAC_SECRET.encode("utf-8"),
        email.strip().lower().encode("utf-8"),
        hashlib.sha256,
    ).digest()
    return base64.b64encode(digest[:16]).decode("ascii")


def create_access_token(user_id: str, client: Literal["app", "web"]) -> tuple[str, str, int]:
    settings = get_settings()
    scope = "read" if client == "web" else "write"
    expire_minutes = (
        settings.WEB_TOKEN_EXPIRE_MINUTES
        if client == "web"
        else settings.APP_TOKEN_EXPIRE_MINUTES
    )
    expires_delta = timedelta(minutes=expire_minutes)
    now = datetime.now(timezone.utc)
    expire_at = now + expires_delta

    payload = {
        "sub": user_id,
        "client": client,
        "scope": scope,
        "iat": int(now.timestamp()),
        "exp": int(expire_at.timestamp()),
    }
    token = jwt.encode(payload, settings.JWT_SECRET_KEY, algorithm=settings.JWT_ALGORITHM)
    return token, scope, int(expires_delta.total_seconds())


class AuthContext:
    def __init__(self, user: User, scope: str, client: str):
        self.user = user
        self.scope = scope
        self.client = client


def get_current_auth(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> AuthContext:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or invalid authorization header",
            headers={"WWW-Authenticate": "Bearer"},
        )

    settings = get_settings()
    try:
        payload = jwt.decode(
            credentials.credentials,
            settings.JWT_SECRET_KEY,
            algorithms=[settings.JWT_ALGORITHM],
        )
    except jwt.ExpiredSignatureError:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Token expired",
            headers={"WWW-Authenticate": "Bearer"},
        )
    except jwt.InvalidTokenError:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid token",
            headers={"WWW-Authenticate": "Bearer"},
        )

    user_id = payload.get("sub")
    scope = payload.get("scope")
    client = payload.get("client")
    if not user_id or scope not in ("read", "write") or client not in ("app", "web"):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid token claims",
        )

    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="User not found",
        )

    return AuthContext(user=user, scope=scope, client=client)


def require_write_scope(auth: AuthContext = Depends(get_current_auth)) -> AuthContext:
    """Enforce that read-scope tokens (client=web) receive 403 on all write endpoints."""
    if not constant_time_equals(auth.scope, "write"):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Read-only web tokens cannot modify vault data. Use the mobile app.",
        )
    return auth


class LoginRateLimiter:
    """Thread-safe in-memory sliding-window rate limiter for login attempts."""

    def __init__(self):
        self._attempts: dict[str, deque[float]] = defaultdict(deque)
        self._lock = threading.Lock()

    def check_and_record(self, key: str, max_attempts: int, window_seconds: int) -> bool:
        now = time.monotonic()
        cutoff = now - window_seconds
        with self._lock:
            q = self._attempts[key]
            while q and q[0] < cutoff:
                q.popleft()
            if len(q) >= max_attempts:
                return False
            q.append(now)
            return True

    def reset(self, key: str | None = None):
        with self._lock:
            if key is None:
                self._attempts.clear()
            else:
                self._attempts.pop(key, None)


login_rate_limiter = LoginRateLimiter()
