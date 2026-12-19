(function () {
  "use strict";

  // In-memory session state ONLY (master password and keys are NEVER persisted)
  let cryptoKey = null;
  let decryptedEntries = [];
  let selectedId = null;
  let activeFilter = "all";
  let idleTimer = null;
  let totpInterval = null;
  let fbApp = null;

  const IDLE_TIMEOUT_MS = 5 * 60 * 1000; // 5 minutes idle auto-logout
  const CONFIG_STORAGE_KEY = "vault_firebase_public_config";

  const loginView = document.getElementById("login-view");
  const vaultView = document.getElementById("vault-view");
  const loginForm = document.getElementById("login-form");
  const loginBtn = document.getElementById("login-btn");
  const demoBtn = document.getElementById("demo-btn");
  const loginError = document.getElementById("login-error");
  const emailInput = document.getElementById("email");
  const passwordInput = document.getElementById("master-password");
  const userEmailBadge = document.getElementById("user-email-badge");
  const logoutBtn = document.getElementById("logout-btn");
  const searchInput = document.getElementById("search-input");
  const entriesList = document.getElementById("entries-list");
  const detailEmpty = document.getElementById("detail-empty");
  const detailContent = document.getElementById("detail-content");
  const mobileSheet = document.getElementById("mobile-sheet");
  const mobileBackdrop = document.getElementById("mobile-sheet-backdrop");
  const sheetTitle = document.getElementById("sheet-title");
  const sheetBody = document.getElementById("sheet-body");
  const sheetCloseBtn = document.getElementById("sheet-close-btn");
  const toastEl = document.getElementById("toast");

  const statusBar = document.getElementById("firebase-status-bar");
  const statusText = document.getElementById("firebase-status-text");
  const toggleConfigBtn = document.getElementById("toggle-config-btn");
  const configPanel = document.getElementById("firebase-config-panel");
  const fbApiKey = document.getElementById("fb-api-key");
  const fbAuthDomain = document.getElementById("fb-auth-domain");
  const fbProjectId = document.getElementById("fb-project-id");
  const fbAppId = document.getElementById("fb-app-id");
  const saveConfigBtn = document.getElementById("save-config-btn");

  function loadFirebaseConfig() {
    const hardcoded = window.FIREBASE_CONFIG || {};
    if (hardcoded.apiKey && hardcoded.projectId && hardcoded.appId) {
      return hardcoded;
    }
    try {
      const saved = JSON.parse(localStorage.getItem(CONFIG_STORAGE_KEY) || "null");
      if (saved && saved.apiKey && saved.projectId && saved.appId) return saved;
    } catch (_) {}
    return null;
  }

  function initFirebaseIfReady() {
    const cfg = loadFirebaseConfig();
    if (!cfg) {
      statusText.textContent = "Firebase: Not configured";
      return false;
    }
    fbApiKey.value = cfg.apiKey || "";
    fbAuthDomain.value = cfg.authDomain || `${cfg.projectId}.firebaseapp.com`;
    fbProjectId.value = cfg.projectId || "";
    fbAppId.value = cfg.appId || "";

    if (!firebase.apps.length) {
      fbApp = firebase.initializeApp({
        apiKey: cfg.apiKey,
        authDomain: cfg.authDomain || `${cfg.projectId}.firebaseapp.com`,
        projectId: cfg.projectId,
        storageBucket: cfg.storageBucket,
        messagingSenderId: cfg.messagingSenderId,
        appId: cfg.appId,
        measurementId: cfg.measurementId,
      });
    } else {
      fbApp = firebase.app();
    }
    statusText.textContent = `Firebase: ${cfg.projectId}`;
    if (window.FIREBASE_CONFIG && window.FIREBASE_CONFIG.apiKey) {
      statusBar.hidden = true;
    }
    return true;
  }

  toggleConfigBtn.addEventListener("click", () => {
    configPanel.hidden = !configPanel.hidden;
  });

  saveConfigBtn.addEventListener("click", () => {
    const cfg = {
      apiKey: fbApiKey.value.trim(),
      authDomain: fbAuthDomain.value.trim() || `${fbProjectId.value.trim()}.firebaseapp.com`,
      projectId: fbProjectId.value.trim(),
      appId: fbAppId.value.trim(),
    };
    if (!cfg.apiKey || !cfg.projectId || !cfg.appId) {
      showToast("Please fill API Key, Project ID, and App ID.");
      return;
    }
    localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
    if (firebase.apps.length) {
      firebase.app().delete().then(() => {
        initFirebaseIfReady();
        configPanel.hidden = true;
        showToast("Firebase config saved.");
      });
    } else {
      initFirebaseIfReady();
      configPanel.hidden = true;
      showToast("Firebase config saved.");
    }
  });

  initFirebaseIfReady();

  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.hidden = false;
    setTimeout(() => {
      toastEl.hidden = true;
    }, 2500);
  }

  function resetIdleTimer() {
    if (!cryptoKey) return;
    clearTimeout(idleTimer);
    idleTimer = setTimeout(() => {
      logout("Logged out after 5 minutes of inactivity.");
    }, IDLE_TIMEOUT_MS);
  }

  ["click", "keydown", "mousemove", "scroll", "touchstart"].forEach((evt) => {
    document.addEventListener(evt, resetIdleTimer, { passive: true });
  });

  async function sha256Hex(text) {
    const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
    return Array.from(new Uint8Array(buf))
      .map((b) => b.toString(16).padStart(2, "0"))
      .join("");
  }

  function logout(reason) {
    cryptoKey = null;
    decryptedEntries = [];
    selectedId = null;
    clearTimeout(idleTimer);
    clearInterval(totpInterval);
    passwordInput.value = "";
    vaultView.hidden = true;
    loginView.hidden = false;
    closeMobileSheet();
    if (fbApp) {
      firebase.auth().signOut().catch(() => {});
    }
    if (reason) showToast(reason);
  }

  logoutBtn.addEventListener("click", () => logout("Logged out."));

  demoBtn.addEventListener("click", () => {
    decryptedEntries = [
      {
        id: "demo-1",
        type: "login",
        data: {
          site: "GitHub",
          category: "website",
          url: "https://github.com",
          username: "nahid.dev@example.com",
          password: "G9#vK2!mP8@qL4$zR7",
          totpSecret: "JBSWY3DPEHPK3PXP",
          recoveryEmail: "backup.nahid@example.com",
          backupCodes: [
            { code: "8492-1048", used: false },
            { code: "3910-5582", used: true },
          ],
          note: "Developer GitHub account with 2FA enabled.",
        },
      },
      {
        id: "demo-2",
        type: "login",
        data: {
          site: "Facebook",
          category: "app",
          packageName: "com.facebook.katana",
          username: "nahid.fb@example.com",
          password: "Fb!92xL#44qP8&mN",
          recoveryPhone: "+880 1700-000000",
        },
      },
      {
        id: "demo-3",
        type: "login",
        data: {
          site: "Office Work Account",
          category: "account",
          username: "emp_2048",
          password: "Work#2026!SecurePass",
          customFields: [
            { label: "Department", value: "Engineering" },
            { label: "PIN", value: "4829" },
          ],
          note: "Internal workstation login.",
        },
      },
      {
        id: "demo-4",
        type: "note",
        data: {
          title: "Router & Backup Wi-Fi Keys",
          body: "Home 5GHz SSID: VaultNet_5G\nPassphrase: Correct-Horse-Battery-2026\nRouter Admin PIN: 9042",
        },
      },
    ];
    userEmailBadge.textContent = "demo@vault.local (Demo)";
    loginView.hidden = true;
    vaultView.hidden = false;
    activeFilter = "all";
    document.querySelectorAll(".tab-btn").forEach((b) => {
      b.classList.toggle("active", b.dataset.filter === "all");
    });
    renderList();
    showToast("Demo Vault loaded (read-only preview).");
  });

  loginForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    loginError.hidden = true;

    if (!initFirebaseIfReady()) {
      configPanel.hidden = false;
      loginError.textContent = "Please configure your Firebase project first.";
      loginError.hidden = false;
      return;
    }

    loginBtn.disabled = true;
    loginBtn.textContent = "Deriving keys...";

    const email = emailInput.value.trim().toLowerCase();
    const masterPassword = passwordInput.value;

    try {
      const db = firebase.firestore();
      const auth = firebase.auth();

      const emailHash = await sha256Hex(email);
      const saltDoc = await db.collection("salts").doc(emailHash).get();
      if (!saltDoc.exists) {
        throw new Error("Account not found. Create an account in the mobile app first.");
      }
      const kdfSalt = saltDoc.data().kdf_salt;

      const derived = await window.VaultCrypto.deriveKeys(masterPassword, kdfSalt);
      passwordInput.value = "";

      const cred = await auth.signInWithEmailAndPassword(email, derived.authKeyB64);
      cryptoKey = derived.cryptoKey;
      userEmailBadge.textContent = email;

      await fetchAndDecryptEntries(cred.user.uid);

      loginView.hidden = true;
      vaultView.hidden = false;
      resetIdleTimer();
    } catch (err) {
      loginError.textContent = err.message || "Login failed";
      loginError.hidden = false;
    } finally {
      loginBtn.disabled = false;
      loginBtn.textContent = "Unlock Vault";
    }
  });

  async function fetchAndDecryptEntries(uid) {
    const db = firebase.firestore();
    const snap = await db.collection("users").doc(uid).collection("entries").get();
    const results = [];

    for (const doc of snap.docs) {
      const item = doc.data();
      if (item.deleted) continue; // Hide Trash in read-only web
      try {
        const jsonStr = await window.VaultCrypto.decryptEntry(cryptoKey, item.ciphertext, item.nonce);
        const data = JSON.parse(jsonStr);
        results.push({ id: doc.id, type: item.type, data });
      } catch (_) {
        // Skip entries that fail decryption
      }
    }
    decryptedEntries = results;
    renderList();
  }

  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".tab-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      activeFilter = btn.dataset.filter;
      renderList();
    });
  });

  searchInput.addEventListener("input", renderList);

  function resolveCategory(item) {
    if (item.type === "note") return "note";
    const d = item.data || {};
    if (d.category) return d.category.toLowerCase();
    if (d.packageName) return "app";
    if (d.url) return "website";
    return "account";
  }

  function renderList() {
    const q = searchInput.value.trim().toLowerCase();
    const filtered = decryptedEntries.filter((e) => {
      const cat = resolveCategory(e);
      if (activeFilter !== "all" && cat !== activeFilter) return false;
      if (!q) return true;
      if (e.type === "login") {
        return (
          (e.data.site || "").toLowerCase().includes(q) ||
          (e.data.username || "").toLowerCase().includes(q) ||
          (e.data.url || "").toLowerCase().includes(q)
        );
      }
      return (
        (e.data.title || "").toLowerCase().includes(q) ||
        (e.data.body || "").toLowerCase().includes(q)
      );
    });

    entriesList.innerHTML = "";
    if (filtered.length === 0) {
      const empty = document.createElement("p");
      empty.className = "subtitle";
      empty.textContent = "No matching items.";
      entriesList.appendChild(empty);
      return;
    }

    for (const item of filtered) {
      const cat = resolveCategory(item);
      const row = document.createElement("div");
      row.className = "entry-row" + (item.id === selectedId ? " active" : "");

      const title = item.type === "login" ? item.data.site || "Login" : item.data.title || "Note";
      const sub = item.type === "login" ? item.data.username || cat : "Secure Note";

      const avatar = document.createElement("div");
      avatar.className = `avatar avatar-${cat}`;
      avatar.textContent =
        cat === "website" ? "W" : cat === "app" ? "A" : cat === "note" ? "N" : "U";

      const meta = document.createElement("div");
      meta.className = "entry-meta";
      const tEl = document.createElement("div");
      tEl.className = "entry-title";
      tEl.textContent = title;
      const pill = document.createElement("span");
      pill.className = "cat-pill";
      pill.textContent = cat.charAt(0).toUpperCase() + cat.slice(1);
      tEl.appendChild(pill);

      const sEl = document.createElement("div");
      sEl.className = "entry-sub";
      sEl.textContent = sub;
      meta.appendChild(tEl);
      meta.appendChild(sEl);

      row.appendChild(avatar);
      row.appendChild(meta);
      row.addEventListener("click", () => selectEntry(item));
      entriesList.appendChild(row);
    }
  }

  function createCopyField(label, value, secret = false) {
    const row = document.createElement("div");
    row.className = "field-row";

    const left = document.createElement("div");
    const lbl = document.createElement("div");
    lbl.className = "field-label";
    lbl.textContent = label;
    const val = document.createElement("div");
    val.className = "field-val" + (secret ? " mono" : "");
    let revealed = !secret;
    val.textContent = revealed ? value || "-" : "••••••••••••";
    left.appendChild(lbl);
    left.appendChild(val);

    const actions = document.createElement("div");
    if (secret && value) {
      const toggleBtn = document.createElement("button");
      toggleBtn.type = "button";
      toggleBtn.className = "btn-text";
      toggleBtn.textContent = "Show";
      toggleBtn.addEventListener("click", () => {
        revealed = !revealed;
        val.textContent = revealed ? value : "••••••••••••";
        toggleBtn.textContent = revealed ? "Hide" : "Show";
      });
      actions.appendChild(toggleBtn);
    }
    if (value) {
      const copyBtn = document.createElement("button");
      copyBtn.type = "button";
      copyBtn.className = "btn-text";
      copyBtn.textContent = "Copy";
      copyBtn.addEventListener("click", async () => {
        await navigator.clipboard.writeText(value);
        showToast(`${label} copied`);
      });
      actions.appendChild(copyBtn);
    }

    row.appendChild(left);
    row.appendChild(actions);
    return row;
  }

  function buildDetailDom(item) {
    clearInterval(totpInterval);
    const wrap = document.createElement("div");

    if (item.type === "note") {
      const card = document.createElement("div");
      card.className = "detail-card";
      const h = document.createElement("h2");
      h.textContent = item.data.title || "Secure Note";
      const body = document.createElement("p");
      body.style.whiteSpace = "pre-wrap";
      body.textContent = item.data.body || "";
      const copyBtn = document.createElement("button");
      copyBtn.type = "button";
      copyBtn.className = "btn-outline";
      copyBtn.textContent = "Copy note";
      copyBtn.addEventListener("click", async () => {
        await navigator.clipboard.writeText(item.data.body || "");
        showToast("Note copied");
      });
      card.appendChild(h);
      card.appendChild(body);
      card.appendChild(copyBtn);
      wrap.appendChild(card);
      return wrap;
    }

    const d = item.data;
    const mainCard = document.createElement("div");
    mainCard.className = "detail-card";
    const h = document.createElement("h2");
    h.textContent = d.site || "Login";
    mainCard.appendChild(h);
    mainCard.appendChild(createCopyField("Username", d.username));
    mainCard.appendChild(createCopyField("Password", d.password, true));
    if (d.url) mainCard.appendChild(createCopyField("Website", d.url));
    wrap.appendChild(mainCard);

    if (d.totpSecret) {
      const totpCard = document.createElement("div");
      totpCard.className = "detail-card";
      const box = document.createElement("div");
      box.className = "totp-box";

      const left = document.createElement("div");
      const lbl = document.createElement("div");
      lbl.className = "field-label";
      lbl.textContent = "2FA Verification Code";
      const codeEl = document.createElement("div");
      codeEl.className = "totp-code";
      codeEl.textContent = "------";
      left.appendChild(lbl);
      left.appendChild(codeEl);

      const right = document.createElement("div");
      const remEl = document.createElement("span");
      remEl.className = "field-label";
      remEl.style.marginRight = "10px";
      const copyTotp = document.createElement("button");
      copyTotp.type = "button";
      copyTotp.className = "btn-text";
      copyTotp.textContent = "Copy";
      let latestCode = "";
      copyTotp.addEventListener("click", async () => {
        if (latestCode) {
          await navigator.clipboard.writeText(latestCode);
          showToast("2FA code copied");
        }
      });
      right.appendChild(remEl);
      right.appendChild(copyTotp);

      box.appendChild(left);
      box.appendChild(right);
      totpCard.appendChild(box);
      wrap.appendChild(totpCard);

      const updateTotp = async () => {
        const res = await window.VaultCrypto.generateTotp(d.totpSecret);
        latestCode = res.code;
        codeEl.textContent = res.code.length === 6 ? `${res.code.slice(0, 3)} ${res.code.slice(3)}` : res.code;
        remEl.textContent = `${res.remaining}s`;
      };
      updateTotp();
      totpInterval = setInterval(updateTotp, 1000);
    }

    if (d.recoveryEmail || d.recoveryPhone) {
      const recCard = document.createElement("div");
      recCard.className = "detail-card";
      if (d.recoveryEmail) recCard.appendChild(createCopyField("Recovery Email", d.recoveryEmail));
      if (d.recoveryPhone) recCard.appendChild(createCopyField("Recovery Phone", d.recoveryPhone));
      wrap.appendChild(recCard);
    }

    if (Array.isArray(d.backupCodes) && d.backupCodes.length > 0) {
      const bcCard = document.createElement("div");
      bcCard.className = "detail-card";
      const bcTitle = document.createElement("div");
      bcTitle.className = "field-label";
      bcTitle.textContent = "Backup Codes (read-only)";
      bcCard.appendChild(bcTitle);

      for (const bc of d.backupCodes) {
        const row = document.createElement("div");
        row.className = "field-row";
        const codeSpan = document.createElement("span");
        codeSpan.className = "mono" + (bc.used ? " code-used" : "");
        codeSpan.textContent = bc.code + (bc.used ? " (used)" : "");
        const copyBtn = document.createElement("button");
        copyBtn.type = "button";
        copyBtn.className = "btn-text";
        copyBtn.textContent = "Copy";
        copyBtn.addEventListener("click", async () => {
          await navigator.clipboard.writeText(bc.code);
          showToast("Backup code copied");
        });
        row.appendChild(codeSpan);
        row.appendChild(copyBtn);
        bcCard.appendChild(row);
      }
      wrap.appendChild(bcCard);
    }

    if (Array.isArray(d.customFields) && d.customFields.length > 0) {
      const cfCard = document.createElement("div");
      cfCard.className = "detail-card";
      for (const cf of d.customFields) {
        cfCard.appendChild(createCopyField(cf.label, cf.value));
      }
      wrap.appendChild(cfCard);
    }

    if (d.note) {
      const noteCard = document.createElement("div");
      noteCard.className = "detail-card";
      noteCard.appendChild(createCopyField("Note", d.note));
      wrap.appendChild(noteCard);
    }

    return wrap;
  }

  function selectEntry(item) {
    selectedId = item.id;
    renderList();

    const dom = buildDetailDom(item);
    if (window.innerWidth <= 768) {
      sheetTitle.textContent = item.type === "login" ? item.data.site || "Details" : item.data.title || "Note";
      sheetBody.innerHTML = "";
      sheetBody.appendChild(dom);
      mobileBackdrop.hidden = false;
      mobileSheet.hidden = false;
    } else {
      detailEmpty.hidden = true;
      detailContent.hidden = false;
      detailContent.innerHTML = "";
      detailContent.appendChild(dom);
    }
  }

  function closeMobileSheet() {
    mobileBackdrop.hidden = true;
    mobileSheet.hidden = true;
  }

  sheetCloseBtn.addEventListener("click", closeMobileSheet);
  mobileBackdrop.addEventListener("click", closeMobileSheet);
})();
