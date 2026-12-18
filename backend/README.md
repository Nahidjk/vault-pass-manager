# Vault Backend

FastAPI + SQLite zero-knowledge backend for the self-hosted password manager.

## Run Locally

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

## Run Tests

```bash
cd backend
pytest -v
```

## Daily SQLite Backup (Cron)

```bash
chmod +x scripts/backup_sqlite.sh
# Add to crontab (runs daily at 02:30 UTC):
# 30 2 * * * /path/to/backend/scripts/backup_sqlite.sh >> /var/log/vault_backup.log 2>&1
```
