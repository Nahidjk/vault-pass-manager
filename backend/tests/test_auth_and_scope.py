import base64
import os
import jwt

from app.config import get_settings
from app.crypto_utils import derive_keys


def _register_and_get_keys(client, email="user@example.com", password="CorrectHorseBatteryStaple!99"):
    salt = os.urandom(16)
    salt_b64 = base64.b64encode(salt).decode("ascii")
    enc_key, auth_key = derive_keys(password, salt)
    auth_key_b64 = base64.b64encode(auth_key).decode("ascii")

    res = client.post(
        "/register",
        json={"email": email, "kdf_salt": salt_b64, "auth_key": auth_key_b64},
    )
    assert res.status_code == 201, res.text
    return enc_key, auth_key_b64, salt_b64, res.json()


def test_web_token_has_read_scope_and_15_min_expiry(client):
    _, auth_key_b64, _, _ = _register_and_get_keys(client)

    res = client.post(
        "/login",
        json={
            "email": "user@example.com",
            "auth_key": auth_key_b64,
            "client": "web",
            "device": "Chrome Desktop",
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["scope"] == "read"
    assert body["expires_in"] == 15 * 60

    settings = get_settings()
    decoded = jwt.decode(body["access_token"], settings.JWT_SECRET_KEY, algorithms=[settings.JWT_ALGORITHM])
    assert decoded["scope"] == "read"
    assert decoded["client"] == "web"
    assert decoded["exp"] - decoded["iat"] == 15 * 60


def test_read_scope_token_gets_403_on_all_write_endpoints(client):
    _, auth_key_b64, _, app_reg = _register_and_get_keys(client)
    app_headers = {"Authorization": f"Bearer {app_reg['access_token']}"}

    # Create an entry with the app (write) token first
    create_res = client.post(
        "/entries",
        headers=app_headers,
        json={"type": "login", "ciphertext": "ZW5jcnlwdGVk", "nonce": "MTIzNDU2Nzg5MDEy"},
    )
    assert create_res.status_code == 201
    entry_id = create_res.json()["id"]

    # Login as web (read-only)
    web_res = client.post(
        "/login",
        json={
            "email": "user@example.com",
            "auth_key": auth_key_b64,
            "client": "web",
            "device": "Firefox",
        },
    )
    assert web_res.status_code == 200
    web_headers = {"Authorization": f"Bearer {web_res.json()['access_token']}"}

    # GET is allowed
    assert client.get("/entries", headers=web_headers).status_code == 200
    assert client.get("/activity", headers=web_headers).status_code == 200

    # Every POST / PUT / DELETE write endpoint must return 403
    assert client.post(
        "/entries",
        headers=web_headers,
        json={"type": "login", "ciphertext": "YWJj", "nonce": "MTIzNDU2Nzg5MDEy"},
    ).status_code == 403

    assert client.put(
        f"/entries/{entry_id}",
        headers=web_headers,
        json={"ciphertext": "dXBkYXRlZA==", "nonce": "MTIzNDU2Nzg5MDEy"},
    ).status_code == 403

    assert client.delete(f"/entries/{entry_id}", headers=web_headers).status_code == 403
    assert client.post(f"/entries/{entry_id}/restore", headers=web_headers).status_code == 403
    assert client.post(
        "/auth/change-password",
        headers=web_headers,
        json={"new_kdf_salt": "bmV3c2FsdDEyMzQ1Ng==", "new_auth_key": "bmV3YXV0aGtleTEyMzQ1Njc4OTAxMjM0NTY="},
    ).status_code == 403


def test_login_rate_limiting(client):
    _register_and_get_keys(client)

    for _ in range(5):
        res = client.post(
            "/login",
            json={
                "email": "user@example.com",
                "auth_key": "wrong-auth-key-value-1234567890",
                "client": "app",
            },
        )
        assert res.status_code == 401

    blocked = client.post(
        "/login",
        json={
            "email": "user@example.com",
            "auth_key": "wrong-auth-key-value-1234567890",
            "client": "app",
        },
    )
    assert blocked.status_code == 429
