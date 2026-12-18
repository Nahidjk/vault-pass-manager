(function (global) {
  "use strict";

  function b64ToBytes(b64) {
    const bin = atob(b64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) {
      bytes[i] = bin.charCodeAt(i);
    }
    return bytes;
  }

  function bytesToB64(bytes) {
    let bin = "";
    for (let i = 0; i < bytes.length; i++) {
      bin += String.fromCharCode(bytes[i]);
    }
    return btoa(bin);
  }

  async function deriveKeys(masterPassword, saltB64) {
    const saltBytes = b64ToBytes(saltB64);

    // Argon2id WASM (hash-wasm): t=3, m=65536 KiB, p=1, len=64
    const derived = await global.hashwasm.argon2id({
      password: masterPassword,
      salt: saltBytes,
      parallelism: 1,
      iterations: 3,
      memorySize: 65536,
      hashLength: 64,
      outputType: "binary",
    });
    const encKeyBytes = derived.slice(0, 32);
    const authKeyBytes = derived.slice(32, 64);

    const cryptoKey = await crypto.subtle.importKey(
      "raw",
      encKeyBytes,
      { name: "AES-GCM" },
      false,
      ["decrypt"]
    );

    // Zero sensitive raw bytes
    encKeyBytes.fill(0);
    derived.fill(0);

    return {
      cryptoKey,
      authKeyB64: bytesToB64(authKeyBytes),
    };
  }

  async function decryptEntry(cryptoKey, ciphertextB64, nonceB64) {
    const ciphertext = b64ToBytes(ciphertextB64);
    const nonce = b64ToBytes(nonceB64);
    const plaintextBuf = await crypto.subtle.decrypt(
      { name: "AES-GCM", iv: nonce, tagLength: 128 },
      cryptoKey,
      ciphertext
    );
    return new TextDecoder().decode(plaintextBuf);
  }

  function decodeBase32(input) {
    const alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    const cleaned = (input || "").toUpperCase().replace(/[\s=]/g, "");
    const out = [];
    let buffer = 0;
    let bits = 0;
    for (let i = 0; i < cleaned.length; i++) {
      const val = alphabet.indexOf(cleaned[i]);
      if (val < 0) continue;
      buffer = (buffer << 5) | val;
      bits += 5;
      if (bits >= 8) {
        bits -= 8;
        out.push((buffer >>> bits) & 0xff);
      }
    }
    return new Uint8Array(out);
  }

  async function generateTotp(secretBase32, period = 30, digits = 6) {
    const keyBytes = decodeBase32(secretBase32);
    if (keyBytes.length === 0) return { code: "------", remaining: period };

    const nowSec = Math.floor(Date.now() / 1000);
    const counter = Math.floor(nowSec / period);
    const remaining = period - (nowSec % period);

    const msg = new ArrayBuffer(8);
    const view = new DataView(msg);
    view.setUint32(0, Math.floor(counter / 0x100000000), false);
    view.setUint32(4, counter >>> 0, false);

    const hmacKey = await crypto.subtle.importKey(
      "raw",
      keyBytes,
      { name: "HMAC", hash: "SHA-1" },
      false,
      ["sign"]
    );
    const sig = new Uint8Array(await crypto.subtle.sign("HMAC", hmacKey, msg));
    const offset = sig[sig.length - 1] & 0x0f;
    const binary =
      ((sig[offset] & 0x7f) << 24) |
      ((sig[offset + 1] & 0xff) << 16) |
      ((sig[offset + 2] & 0xff) << 8) |
      (sig[offset + 3] & 0xff);

    const otp = (binary % Math.pow(10, digits)).toString().padStart(digits, "0");
    return { code: otp, remaining };
  }

  global.VaultCrypto = {
    deriveKeys,
    decryptEntry,
    generateTotp,
  };
})(window);
