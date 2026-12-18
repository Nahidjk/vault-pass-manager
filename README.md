# Self-Hosted Zero-Knowledge Password Manager

A free, open-source, self-hosted password manager monorepo with zero third-party cloud dependencies:
- `/backend`: Python FastAPI + SQLite + JWT + Argon2id auth + rate limiting + strict read/write scope enforcement
- `/android`: Kotlin + Jetpack Compose + Material 3 + Room + WorkManager + Biometric Keystore + Android AutofillService
- `/web`: Plain HTML/CSS/JS read-only web vault served by FastAPI (Argon2id + Web Crypto AES-256-GCM in browser)

---

## 1. Run Locally (Backend + Read-Only Web)

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Edit .env and set strong random JWT_SECRET_KEY and SALT_HMAC_SECRET
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

Open `http://localhost:8000` in your browser for the read-only web vault.

### Run Automated Backend Tests

```bash
cd backend
pytest -v
```

Tests cover:
- Key derivation (Argon2id 64-byte split) and AES-256-GCM encryption/decryption round-trip
- Read-scope (`client="web"`) tokens receiving `403` on all `POST`/`PUT`/`DELETE` write endpoints and 15-minute expiry
- RFC 6238 TOTP 6-digit code generation
- Soft delete to Trash, restore within 30 days, and automatic purge after 30 days

---

## 2. Deploy on Your Own Server Behind HTTPS

1. Point your domain (e.g. `vault.example.com`) to your server IP.
2. Update `backend/nginx/nginx.conf` with your domain name and `backend/.env` with production secrets and `CORS_ORIGINS=https://vault.example.com`.
3. Obtain the initial Let's Encrypt certificate:
   ```bash
   cd backend
   docker compose run --rm certbot certonly --webroot -w /var/www/certbot -d vault.example.com
   ```
4. Start the full stack (FastAPI + Nginx + automatic Certbot renewal):
   ```bash
   docker compose up -d --build
   ```

---

## 3. Build the Android APK

Open `/android` in Android Studio (or run Gradle from the `android/` directory):

```bash
cd android
./gradlew assembleDebug
# Or for a signed release APK:
./gradlew assembleRelease
```

The debug APK is output to `android/app/build/outputs/apk/debug/app-debug.apk`.
To run Android unit tests:
```bash
./gradlew testDebugUnitTest
```

---

## 4. Back Up the SQLite Database

Use `backend/scripts/backup_sqlite.sh` (uses `sqlite3 .backup` so it is safe while the server is running):

```bash
chmod +x backend/scripts/backup_sqlite.sh
./backend/scripts/backup_sqlite.sh
```

Schedule daily backups via `cron` (`crontab -e`):
```cron
30 2 * * * /path/to/backend/scripts/backup_sqlite.sh >> /var/log/vault_backup.log 2>&1
```

---

## 5. Security Model Explained Simply

- **Zero-knowledge**: Your master password never leaves your phone or browser.
- **Two keys from one password**: Argon2id derives 64 bytes from your master password and per-user salt. The first 32 bytes encrypt/decrypt your vault locally with AES-256-GCM; the last 32 bytes are sent to the server as your login secret (and re-hashed with Argon2 on the server).
- **Server sees only ciphertext**: Even if someone steals the SQLite file from your server, they cannot read your passwords, notes, recovery codes, or TOTP secrets.
- **Read-only web**: Logging in from the web issues a 15-minute `read`-scope token. The server rejects any `POST`, `PUT`, or `DELETE` with `403 Forbidden`. Only the Android app can add, edit, delete, or restore entries.
- **Device protections**: Android uses `FLAG_SECURE` (blocks screenshots), `allowBackup="false"`, Android Keystore biometric key wrapping, sensitive clipboard auto-clear, and strict domain/package matching for Autofill.

---

## সংক্ষিপ্ত বাংলা সারাংশ (Bengali Summary)

এটি একটি সম্পূর্ণ ফ্রি, ওপেন-সোর্স এবং সেলফ-হোস্টেড পাসওয়ার্ড ম্যানেজার। আপনার সব ডেটা শুধুমাত্র আপনার নিজের সার্ভারে সংরক্ষিত থাকে—কোনো থার্ড-পার্টি ক্লাউড বা ফায়ারবেস ব্যবহার করা হয়নি।

- **জিরো-নলেজ নিরাপত্তা**: আপনার মাস্টার পাসওয়ার্ড কখনোই সার্ভারে যায় না। ডিভাইস বা ব্রাউজারেই Argon2id ও AES-256-GCM দিয়ে সব পাসওয়ার্ড, নোট, রিকভারি কোড এবং TOTP সিক্রেট এনক্রিপ্ট ও ডিক্রিপ্ট হয়। সার্ভার শুধু এনক্রিপ্টেড ডেটা রাখে।
- **অ্যান্ড্রয়েড অ্যাপ (`/android`)**: এটিই পাসওয়ার্ড বা নোট যোগ, এডিট ও ডিলিট করার একমাত্র মাধ্যম। এতে ফিঙ্গারপ্রিন্ট লক, অটোফিল, অটো-ক্লিপবোর্ড ক্লিয়ার, স্ক্রিনশট ব্লক এবং অফলাইন সিঙ্ক রয়েছে।
- **রিড-অনি ওয়েবসাইট (`/web`)**: ব্রাউজার থেকে শুধু পাসওয়ার্ড ও নোট দেখা এবং কপি করা যাবে। ওয়েব টোকেনের মেয়াদ ১৫ মিনিট এবং সার্ভার ওয়েব থেকে যেকোনো পরিবর্তন (`403`) ব্লক করে দেয়।
- **ব্যাকআপ**: `backend/scripts/backup_sqlite.sh` স্ক্রিপ্ট দিয়ে প্রতিদিন নিরাপদে SQLite ডেটাবেজের ব্যাকআপ নিতে পারবেন।
