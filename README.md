# Vault Password Manager (Firebase + Zero-Knowledge + Glass UI)

A free, open-source, zero-knowledge password manager powered by **Firebase Auth + Cloud Firestore** (24/7 always-online sync) with a **Glass UI** design:
- `/android`: Kotlin + Jetpack Compose + Material 3 Glass UI + Room offline cache + WorkManager + Biometric Keystore + Android AutofillService
- `/web`: Plain HTML/CSS/JS read-only web vault hosted on GitHub Pages (Argon2id + Web Crypto AES-256-GCM in browser)
- `firestore.rules`: Firestore security rules restricting all vault data to the authenticated owner

---

## 1. Firebase Setup (3 Minutes, Free Spark Plan)

1. Go to [Firebase Console](https://console.firebase.google.com/) and create a new project.
2. Enable **Authentication** → **Sign-in method** → **Email/Password**.
3. Create **Cloud Firestore** database (Production mode).
4. In Firestore **Rules**, paste the contents of `firestore.rules` and click **Publish**.
5. Go to **Project Settings** → **Your apps** → Add a **Web app** (`</>`) to get:
   - `apiKey`
   - `authDomain`
   - `projectId`
   - `appId`
6. Enter these 3–4 values in the **Firebase Setup** dialog inside the Android app and on the Web Vault login page (or put them in `web/firebase-config.js`).

---

## 2. Build the Android APK

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

---

## 3. Security Model Explained Simply

- **Zero-knowledge**: Your master password never leaves your phone or browser.
- **Two keys from one password**: Argon2id derives 64 bytes from your master password and per-user salt. The first 32 bytes encrypt/decrypt your vault locally with AES-256-GCM; the last 32 bytes are used as the Firebase Auth credential.
- **Firebase stores only ciphertext**: Even with full database access, only encrypted blobs and random nonces are stored.
- **Read-only web**: The GitHub Pages web app has no add, edit, delete, or restore UI and auto-logs out after 5 minutes of inactivity.

---

## সংক্ষিপ্ত বাংলা সারাংশ (Bengali Summary)

এটি একটি জিরো-নলেজ পাসওয়ার্ড ম্যানেজার যা **Firebase (Auth + Firestore)** ব্যবহার করে সবসময় অনলাইনে সিঙ্ক থাকে এবং **Glass UI** ডিজাইনে তৈরি:

- **জিরো-নলেজ নিরাপত্তা**: আপনার মাস্টার পাসওয়ার্ড কখনোই সার্ভারে যায় না। ডিভাইস ও ব্রাউজারেই Argon2id ও AES-256-GCM দিয়ে সব পাসওয়ার্ড এনক্রিপ্ট ও ডিক্রিপ্ট হয়। Firebase-এ শুধু এনক্রিপ্টেড ডেটা সংরক্ষিত থাকে।
- **অ্যান্ড্রয়েড অ্যাপ (`/android`)**: পাসওয়ার্ড ও নোট যোগ/এডিট/ডিলিট করার একমাত্র মাধ্যম। এতে ফিঙ্গারপ্রিন্ট লক, অটোফিল, অটো-ক্লিপবোর্ড ক্লিয়ার এবং অফলাইন ক্যাশ রয়েছে।
- **রিড-অনি ওয়েবসাইট (`/web`)**: GitHub Pages-এ হোস্ট করা—ব্রাউজার থেকে শুধু পাসওয়ার্ড ও নোট দেখা ও কপি করা যাবে।
