import base64
import hashlib
import hmac
import os
import struct
import time

from argon2.low_level import Type, hash_secret_raw
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

# Standardized KDF parameters across Android, Web, and tests
ARGON2_TIME_COST = 3
ARGON2_MEMORY_COST = 65536  # 64 MiB in KiB
ARGON2_PARALLELISM = 1
ARGON2_HASH_LEN = 64


def derive_keys(master_password: str, salt: bytes) -> tuple[bytes, bytes]:
    """
    Derive 64 bytes using Argon2id:
    - first 32 bytes: AES-256-GCM encryption key
    - last 32 bytes: auth key sent to the server
    """
    derived = hash_secret_raw(
        secret=master_password.encode("utf-8"),
        salt=salt,
        time_cost=ARGON2_TIME_COST,
        memory_cost=ARGON2_MEMORY_COST,
        parallelism=ARGON2_PARALLELISM,
        hash_len=ARGON2_HASH_LEN,
        type=Type.ID,
    )
    return derived[:32], derived[32:]


def encrypt_entry(encryption_key: bytes, plaintext_json: str) -> tuple[str, str]:
    """Encrypt plaintext JSON with AES-256-GCM and a random 12-byte nonce."""
    nonce = os.urandom(12)
    aesgcm = AESGCM(encryption_key)
    ciphertext = aesgcm.encrypt(nonce, plaintext_json.encode("utf-8"), None)
    return (
        base64.b64encode(ciphertext).decode("ascii"),
        base64.b64encode(nonce).decode("ascii"),
    )


def decrypt_entry(encryption_key: bytes, ciphertext_b64: str, nonce_b64: str) -> str:
    """Decrypt base64 ciphertext+tag with AES-256-GCM."""
    ciphertext = base64.b64decode(ciphertext_b64)
    nonce = base64.b64decode(nonce_b64)
    aesgcm = AESGCM(encryption_key)
    plaintext = aesgcm.decrypt(nonce, ciphertext, None)
    return plaintext.decode("utf-8")


def generate_totp(secret_base32: str, timestamp: int | None = None, period: int = 30, digits: int = 6) -> tuple[str, int]:
    """
    Generate RFC 6238 TOTP code and remaining seconds in current window.
    """
    cleaned = secret_base32.strip().replace(" ", "").upper()
    padding = (-len(cleaned)) % 8
    key = base64.b32decode(cleaned + ("=" * padding), casefold=True)

    now = int(time.time()) if timestamp is None else int(timestamp)
    counter = now // period
    remaining = period - (now % period)

    msg = struct.pack(">Q", counter)
    digest = hmac.new(key, msg, hashlib.sha1).digest()
    offset = digest[-1] & 0x0F
    binary = struct.unpack(">I", digest[offset : offset + 4])[0] & 0x7FFFFFFF
    otp = binary % (10**digits)
    return str(otp).zfill(digits), remaining
