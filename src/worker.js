/**
 * APTunnel Admin Bot — Cloudflare Worker
 * =======================================
 * Backend untuk fitur "Config Otomatis" di APK APTunnel.
 *
 * Fungsi:
 *  1. Menjalankan Bot Telegram (webhook) yang dipakai ADMIN untuk mengirim
 *     config ke semua pengguna APK. Config disimpan di Cloudflare KV.
 *  2. Menyediakan endpoint GET /config yang dibaca APK
 *     (format: {"updated": "...", "configs": [{name, link, date, note}]}).
 *  3. GET /setup -> pasang webhook Telegram SECARA OTOMATIS ke Worker ini.
 *
 * Route:
 *   GET  /            -> halaman status
 *   GET  /setup       -> setWebhook otomatis ke <origin>/telegram
 *   POST /telegram    -> webhook Telegram (jangan dipanggil manual)
 *   GET  /config      -> daftar config untuk APK (APK AutoConfigActivity)
 *
 * Env/secret (wrangler):
 *   BOT_TOKEN      (WAJIB, secret)  token bot dari @BotFather
 *   ADMIN_ID       (vars, opsional) id Telegram admin, default 7545471466
 *   FETCH_KEY      (secret, opsional) kalau diisi, GET /config wajib ?key=
 *   WEBHOOK_SECRET (secret, opsional) secret_token webhook Telegram
 *   CONFIG_KV      (binding KV)     penyimpanan daftar config
 */

const KV_KEY = "configs";
const DEFAULT_ADMIN_ID = "7545471466";

// ---------- util ----------

function pad(n) { return String(n).padStart(2, "0"); }

// Tanggal & jam zona Asia/Jakarta (UTC+7), format "YYYY-MM-DD HH:mm"
function nowJakarta() {
  const d = new Date(Date.now() + 7 * 3600 * 1000);
  return {
    date: `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())}`,
    time: `${pad(d.getUTCHours())}:${pad(d.getUTCMinutes())}`,
  };
}

function jsonResp(data, status = 200) {
  return new Response(JSON.stringify(data, null, 2), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

function htmlResp(body, status = 200) {
  return new Response(body, {
    status,
    headers: { "content-type": "text/html; charset=utf-8" },
  });
}

function esc(s) {
  return String(s ?? "")
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}

async function tg(env, method, body) {
  const r = await fetch(`https://api.telegram.org/bot${env.BOT_TOKEN}/${method}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body ?? {}),
  });
  try { return await r.json(); } catch { return { ok: false, description: "respons tidak valid" }; }
}

async function reply(env, chatId, htmlText) {
  await tg(env, "sendMessage", {
    chat_id: chatId,
    text: htmlText,
    parse_mode: "HTML",
    disable_web_page_preview: true,
  });
}

// ---------- penyimpanan (KV) ----------

function emptyList() {
  return { updated: nowJakarta().date, configs: [] };
}

async function getList(env) {
  try {
    const raw = await env.CONFIG_KV.get(KV_KEY);
    if (raw) {
      const o = JSON.parse(raw);
      if (o && Array.isArray(o.configs)) return o;
    }
  } catch (e) { /* KV rusak/format salah -> mulai dari kosong */ }
  return emptyList();
}

async function putList(env, list) {
  const t = nowJakarta();
  list.updated = `${t.date} ${t.time}`;
  await env.CONFIG_KV.put(KV_KEY, JSON.stringify(list));
}

// ---------- pengolahan config ----------

// Ambil baris-baris yang tampak seperti link/URI config dari teks bebas.
// Menerima: aptunnel://, 1ftunnel://, vless://, vmess://, trojan://, ss://,
// ssh://, http(s):// (subscription), dan baris lain yang memuat "://".
function extractLinks(text) {
  const out = [];
  const seen = new Set();
  for (let line of String(text ?? "").split(/\r?\n/)) {
    line = line.trim().replace(/^[`"'<\[]+|[`"'>\]]+$/g, "").trim();
    if (!line || !line.includes("://")) continue;
    if (seen.has(line)) continue;
    seen.add(line);
    out.push(line);
  }
  return out;
}

function nextNumber(list) {
  let max = 0;
  for (const c of list.configs) {
    const m = String(c.name || "").match(/#(\d+)/);
    if (m) max = Math.max(max, parseInt(m[1], 10) || 0);
  }
  return max + 1;
}

function makeEntry(list, link, note) {
  const t = nowJakarta();
  return {
    name: `Config Admin #${nextNumber(list)} (${t.date})`,
    link,
    date: t.date,
    note: note || "Dikirim Admin via Bot",
  };
}

function addEntries(list, links) {
  const existing = new Set(list.configs.map(c => c.link));
  let added = 0;
  for (const link of links) {
    if (existing.has(link)) continue;
    existing.add(link);
    list.configs.push(makeEntry(list, link));
    added++;
  }
  return added;
}

function validateListObject(o) {
  if (!o || !Array.isArray(o.configs)) return "JSON harus punya array \"configs\"";
  const cleaned = [];
  for (let i = 0; i < o.configs.length; i++) {
    const e = o.configs[i];
    const link = String(e && e.link || "").trim();
    if (!link.includes("://")) return `configs[${i}].link tidak valid: ${JSON.stringify(e && e.link || null)}`;
    cleaned.push({
      name: String(e.name || "").trim() || `Config Admin #${i + 1}`,
      link,
      date: String(e.date || "").trim() || nowJakarta().date,
      note: String(e.note || "").trim() || "Dikirim Admin via Bot",
    });
  }
  o.configs = cleaned;
  if (typeof o.updated !== "string" || !o.updated.trim()) o.updated = nowJakarta().date;
  return null;
}

// ---------- perintah bot ----------

const HELP = [
  "<b>Bot Admin APTunnel</b>",
  "",
  "Kirim config untuk pengguna APK APTunnel:",
  "&#8226; Kirim/paste <b>link config langsung</b> (aptunnel://, vless://, vmess://, trojan://, ss://, ssh:// — satu per baris) -&gt; <b>ditambahkan</b> ke daftar.",
  "&#8226; <code>/tambah</code> + link -&gt; tambahkan.",
  "&#8226; <code>/ganti</code> + link -&gt; ganti seluruh daftar.",
  "&#8226; Kirim <b>file .json</b> berisi daftar lengkap -&gt; ganti seluruh daftar.",
  "&#8226; Kirim <b>file .txt</b> berisi link -&gt; tambahkan.",
  "&#8226; <code>/lihat</code> -&gt; lihat daftar saat ini.",
  "&#8226; <code>/hapus</code> -&gt; kosongkan daftar.",
  "&#8226; <code>/status</code> -&gt; cek webhook &amp; jumlah config.",
  "&#8226; <code>/setup</code> -&gt; pasang webhook otomatis (sekali saja setelah deploy).",
].join("\n");

async function handleAdminCommand(env, request, chatId, msg) {
  const text = String(msg.text || "");
  const cmd = text.split(/[\s@]+/)[0].toLowerCase();
  const args = text.slice(cmd.length).trim();
  const t = nowJakarta();

  switch (cmd) {
    case "/start":
    case "/help":
      await reply(env, chatId, HELP);
      return;

    case "/setup": {
      const origin = new URL(request.url).origin;
      const r = await tg(env, "setWebhook", {
        url: `${origin}/telegram`,
        allowed_updates: ["message"],
        drop_pending_updates: true,
        ...(env.WEBHOOK_SECRET ? { secret_token: env.WEBHOOK_SECRET } : {}),
      });
      await reply(env, chatId, r.ok
        ? `Webhook terpasang otomatis:\n<code>${esc(r.result.url ?? origin + "/telegram")}</code>`
        : `Gagal setWebhook: ${esc(r.description || "?")}`);
      return;
    }

    case "/status": {
      const list = await getList(env);
      const wh = await tg(env, "getWebhookInfo");
      const url = wh.ok ? (wh.result.url || "(belum diset)") : "(gagal cek)";
      const pending = wh.ok ? (wh.result.pending_update_count ?? 0) : "?";
      const lastErr = wh.ok && wh.result.last_error_message ? `\nError terakhir: ${esc(wh.result.last_error_message)}` : "";
      await reply(env, chatId,
        `Webhook: <code>${esc(url)}</code>\nPending: ${pending}${lastErr}\nConfig tersimpan: <b>${list.configs.length}</b>\nTerakhir diperbarui: ${esc(list.updated || "-")}`);
      return;
    }

    case "/lihat": {
      const list = await getList(env);
      if (!list.configs.length) { await reply(env, chatId, "Daftar config <b>KOSONG</b>."); return; }
      const lines = list.configs.map((c, i) =>
        `${i + 1}. <b>${esc(c.name)}</b>\n    <code>${esc(c.link.length > 60 ? c.link.slice(0, 60) + "..." : c.link)}</code>${c.note ? `\n    ${esc(c.note)}` : ""}`);
      await reply(env, chatId, `<b>Daftar config (${list.configs.length})</b>\n${lines.join("\n")}\n\nTerakhir diperbarui: ${esc(list.updated)}`);
      return;
    }

    case "/hapus": {
      await putList(env, emptyList());
      await reply(env, chatId, "Daftar config <b>dikosongkan</b>.");
      return;
    }

    case "/tambah":
    case "/ganti": {
      const links = extractLinks(args);
      if (!links.length) {
        await reply(env, chatId, `Tidak ada link valid di pesan. Contoh:\n<code>${cmd}\naptunnel://c/xxxx\nvless://uuid@host:443?...#nama</code>`);
        return;
      }
      let list = await getList(env);
      if (cmd === "/ganti") list = emptyList();
      const added = addEntries(list, links);
      await putList(env, list);
      await reply(env, chatId,
        `${cmd === "/ganti" ? "Daftar DIGANTI" : "Config DITAMBAHKAN"}: <b>${added}</b> baru (total ${list.configs.length}).\nUpdate: ${esc(list.updated)} ${t.time ? "(" + t.time + " WIB)" : ""}\n\nAPK: buka <b>Config Otomatis</b> -&gt; tap <b>Perbarui</b>.`);
      return;
    }
  }

  // bukan perintah -> anggap /tambah
  if (text.includes("://")) {
    const links = extractLinks(text);
    const list = await getList(env);
    const added = addEntries(list, links);
    await putList(env, list);
    await reply(env, chatId,
      `Config DITAMBAHKAN: <b>${added}</b> baru (total ${list.configs.length}).\nUpdate: ${esc(list.updated)}\n\nAPK: buka <b>Config Otomatis</b> -&gt; tap <b>Perbarui</b>.`);
    return;
  }

  await reply(env, chatId, "Pesan tidak dipahami. Kirim link config, atau /help untuk bantuan.");
}

async function handleDocument(env, chatId, msg) {
  const doc = msg.document || {};
  const name = String(doc.file_name || "");
  try {
    const gf = await tg(env, "getFile", { file_id: doc.file_id });
    if (!gf.ok || !gf.result.file_path) throw new Error("getFile gagal");
    const r = await fetch(`https://api.telegram.org/file/bot${env.BOT_TOKEN}/${gf.result.file_path}`);
    const content = await r.text();

    if (name.toLowerCase().endsWith(".json")) {
      const o = JSON.parse(content);
      const err = validateListObject(o);
      if (err) throw new Error(err);
      await putList(env, o);
      await reply(env, chatId, `Daftar DIGANTI dari file <b>${esc(name)}</b>: <b>${o.configs.length}</b> config.\nUpdate: ${esc(o.updated)}`);
      return;
    }

    // bukan .json -> perlakukan sebagai daftar link
    const links = extractLinks(content);
    if (!links.length) throw new Error("tidak ada link di file");
    const list = await getList(env);
    const added = addEntries(list, links);
    await putList(env, list);
    await reply(env, chatId, `Config DITAMBAHKAN dari <b>${esc(name)}</b>: <b>${added}</b> baru (total ${list.configs.length}).`);
  } catch (e) {
    await reply(env, chatId, `Gagal memproses file: ${esc(e.message)}. Gunakan file .json berformat daftar config atau .txt berisi link.`);
  }
}

async function handleUpdate(env, request, update) {
  const msg = update.message;
  if (!msg || !msg.chat) return;
  const chatId = String(msg.chat.id);
  const adminId = String(env.ADMIN_ID || DEFAULT_ADMIN_ID);

  if (!env.BOT_TOKEN) {
    console.error("BOT_TOKEN belum diset (wrangler secret put BOT_TOKEN)");
    return;
  }

  if (chatId !== adminId) {
    await reply(env, chatId, "Bot khusus admin APTunnel. Untuk mendapat config: buka aplikasi APTunnel &gt; <b>Config Otomatis</b>.");
    return;
  }

  if (msg.document) { await handleDocument(env, chatId, msg); return; }
  await handleAdminCommand(env, request, chatId, msg);
}

// ---------- router ----------

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    // ---- webhook Telegram ----
    if (path === "/telegram" && request.method === "POST") {
      if (env.WEBHOOK_SECRET) {
        const got = request.headers.get("x-telegram-bot-api-secret-token") || "";
        if (got !== env.WEBHOOK_SECRET) return jsonResp({ ok: false }, 401);
      }
      try {
        const update = await request.json();
        ctx.waitUntil(handleUpdate(env, request, update));
      } catch (e) {
        console.error("update rusak:", e);
      }
      return jsonResp({ ok: true });
    }

    // ---- endpoint APK: daftar config ----
    if (path === "/config" && request.method === "GET") {
      if (env.FETCH_KEY && url.searchParams.get("key") !== env.FETCH_KEY) {
        return jsonResp({ error: "key tidak valid" }, 403);
      }
      const list = await getList(env);
      return jsonResp(list);
    }

    // ---- setWebhook otomatis ----
    if (path === "/setup" && request.method === "GET") {
      if (!env.BOT_TOKEN) {
        return htmlResp("<h1>BOT_TOKEN belum diset</h1><p>Jalankan: <code>wrangler secret put BOT_TOKEN</code></p>", 500);
      }
      const origin = url.origin;
      const r = await tg(env, "setWebhook", {
        url: `${origin}/telegram`,
        allowed_updates: ["message"],
        drop_pending_updates: true,
        ...(env.WEBHOOK_SECRET ? { secret_token: env.WEBHOOK_SECRET } : {}),
      });
      const info = await tg(env, "getWebhookInfo");
      return jsonResp({ setWebhook: r, webhookInfo: info.ok ? info.result : null });
    }

    // ---- halaman status ----
    if (path === "/" && request.method === "GET") {
      let count = "?";
      try { count = String((await getList(env)).configs.length); } catch (e) {}
      const hasToken = env.BOT_TOKEN ? "ya" : "BELUM (wrangler secret put BOT_TOKEN)";
      return htmlResp(`<!doctype html><html><head><meta charset="utf-8"><title>APTunnel Admin Bot</title></head>
<body style="font-family:system-ui;max-width:640px;margin:40px auto;line-height:1.6">
<h1>APTunnel Admin Bot</h1>
<p>Worker aktif. BOT_TOKEN: <b>${hasToken}</b>. Config tersimpan: <b>${count}</b>.</p>
<ul>
<li>APK mengambil daftar: <a href="/config">/config</a></li>
<li>Pasang webhook otomatis: <a href="/setup">/setup</a> (klik sekali setelah deploy, atau kirim /setup ke bot)</li>
<li>Admin mengelola config lewat chat Telegram bot: /help</li>
</ul>
<p>Format /config: <code>{"updated":"...","configs":[{"name","link","date","note"}]}</code></p>
</body></html>`);
    }

    return jsonResp({ error: "route tidak dikenal" }, 404);
  },
};
