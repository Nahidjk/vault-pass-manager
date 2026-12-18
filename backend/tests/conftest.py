import os
import sys
import tempfile

import pytest
from fastapi.testclient import TestClient

# Ensure backend/ is on sys.path
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))

# Use a temporary SQLite DB for tests
_tmp_dir = tempfile.mkdtemp(prefix="vault_test_")
os.environ["DATABASE_URL"] = f"sqlite:///{os.path.join(_tmp_dir, 'test_vault.db')}"
os.environ["JWT_SECRET_KEY"] = "test-jwt-secret-key-at-least-32-bytes-long"
os.environ["SALT_HMAC_SECRET"] = "test-salt-hmac-secret-key"
os.environ["APP_ENV"] = "test"

from app.database import Base, engine  # noqa: E402
from app.main import app  # noqa: E402
from app.security import login_rate_limiter  # noqa: E402


@pytest.fixture(autouse=True)
def reset_db():
    Base.metadata.drop_all(bind=engine)
    Base.metadata.create_all(bind=engine)
    login_rate_limiter.reset()
    yield


@pytest.fixture()
def client():
    with TestClient(app) as c:
        yield c
