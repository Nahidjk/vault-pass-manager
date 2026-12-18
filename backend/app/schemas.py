from datetime import datetime
from typing import Literal, Optional
from pydantic import BaseModel, Field, field_validator


class SaltResponse(BaseModel):
    kdf_salt: str


class RegisterRequest(BaseModel):
    email: str = Field(min_length=3, max_length=320)
    kdf_salt: str = Field(min_length=8, max_length=128)
    auth_key: str = Field(min_length=16, max_length=256)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        cleaned = v.strip().lower()
        if "@" not in cleaned or "." not in cleaned.split("@")[-1]:
            raise ValueError("Invalid email address")
        return cleaned


class LoginRequest(BaseModel):
    email: str = Field(min_length=3, max_length=320)
    auth_key: str = Field(min_length=16, max_length=256)
    client: Literal["app", "web"]
    device: str = Field(default="Unknown device", max_length=256)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    scope: Literal["read", "write"]
    expires_in: int


class ChangePasswordRequest(BaseModel):
    new_kdf_salt: str = Field(min_length=8, max_length=128)
    new_auth_key: str = Field(min_length=16, max_length=256)


class EntryCreate(BaseModel):
    id: Optional[str] = Field(default=None, max_length=36)
    type: Literal["login", "note"]
    ciphertext: str = Field(min_length=1)
    nonce: str = Field(min_length=8, max_length=64)
    updated_at: Optional[datetime] = None


class EntryUpdate(BaseModel):
    type: Optional[Literal["login", "note"]] = None
    ciphertext: str = Field(min_length=1)
    nonce: str = Field(min_length=8, max_length=64)
    updated_at: Optional[datetime] = None


class EntryResponse(BaseModel):
    id: str
    type: Literal["login", "note"]
    ciphertext: str
    nonce: str
    updated_at: datetime
    deleted: bool
    deleted_at: Optional[datetime] = None

    model_config = {"from_attributes": True}


class ActivityResponse(BaseModel):
    id: str
    client: Literal["app", "web"]
    device: str
    ip: str
    time: datetime

    model_config = {"from_attributes": True}
