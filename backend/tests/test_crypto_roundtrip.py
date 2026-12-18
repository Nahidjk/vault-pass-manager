import json
import os

import pytest
from cryptography.exceptions import InvalidTag

from app.crypto_utils import decrypt_entry, derive_keys, encrypt_entry


def test_key_derivation_and_aes_gcm_roundtrip():
    salt = os.urandom(16)
    enc_key, auth_key = derive_keys("MySuperSecretMasterPass#2026", salt)

    assert len(enc_key) == 32
    assert len(auth_key) == 32
    assert enc_key != auth_key

    # Deterministic for same password + salt
    enc_key_2, auth_key_2 = derive_keys("MySuperSecretMasterPass#2026", salt)
    assert enc_key == enc_key_2
    assert auth_key == auth_key_2

    payload = json.dumps(
        {
            "site": "github.com",
            "username": "alice",
            "password": "correct-horse-battery-staple",
            "recoveryEmail": "alice.recovery@example.com",
            "backupCodes": [{"code": "ABCD-1234", "used": False}],
            "totpSecret": "JBSWY3DPEHPK3PXP",
        }
    )

    ciphertext_b64, nonce_b64 = encrypt_entry(enc_key, payload)
    decrypted = decrypt_entry(enc_key, ciphertext_b64, nonce_b64)
    assert json.loads(decrypted) == json.loads(payload)


def test_decrypt_fails_with_wrong_key():
    salt = os.urandom(16)
    enc_key, _ = derive_keys("PasswordOne", salt)
    wrong_key, _ = derive_keys("PasswordTwo", salt)

    ciphertext_b64, nonce_b64 = encrypt_entry(enc_key, '{"secret":"data"}')
    with pytest.raises(InvalidTag):
        decrypt_entry(wrong_key, ciphertext_b64, nonce_b64)
