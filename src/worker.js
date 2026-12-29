/**
 * APTunnel Admin Bot — Cloudflare Worker
 * =======================================
 * Backend untuk fitur "Config Otomatis" di APK APTunnel.
 *
 * Fungsi:
 *  1. Menjalankan Bot Telegram (webhook) yang dipakai ADMIN untuk mengirim
 *     config ke semua pengguna APK. Config disimpan di Cloudflare KV.
 *  2. Menyediakan endpoint GET /config yang dibaca APK
 *     (format: {"updated": "...", "configs": [{name, link, date, note,
 *     used?, quota?}]}) — used/quota = info pemakaian opsional.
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
const GREET_KEY = "greeting";   // saklar greeting tahun baru (petasan)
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

async function replyMarkup(env, chatId, htmlText, markup) {
  await tg(env, "sendMessage", {
    chat_id: chatId,
    text: htmlText,
    parse_mode: "HTML",
    disable_web_page_preview: true,
    ...(markup ? { reply_markup: markup } : {}),
  });
}

// PERBAIKAN OTOMATIS webhook (permintaan pemilik 2026-12-29: 'gak berpungsi
// tombol berikutnya'): webhook yang dipasang LAMA masih allowed_updates
// ["message"], jadi tekanan tombol ⬅️➡️ (callback_query) tidak pernah sampai
// ke Worker. Saat /lihat dikirim, webhook dicek & dinaikkan otomatis —
// tidak perlu /setup manual lagi. Tanpa drop_pending_updates (pesan aman).
async function ensureWebhookUpdates(env, request) {
  try {
    const info = await tg(env, "getWebhookInfo");
    const au = info.ok && Array.isArray(info.result.allowed_updates)
      ? info.result.allowed_updates
      : null;
    if (au && !au.includes("callback_query")) {
      const origin = new URL(request.url).origin;
      await tg(env, "setWebhook", {
        url: `${origin}/telegram`,
        allowed_updates: ["message", "callback_query"],
        ...(env.WEBHOOK_SECRET ? { secret_token: env.WEBHOOK_SECRET } : {}),
      });
    }
  } catch (e) { /* cek gagal -> /setup manual tetap tersedia */ }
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

// ---------- saklar greeting tahun baru (petasan) ----------

async function getGreeting(env) {
  try {
    const raw = await env.CONFIG_KV.get(GREET_KEY);
    if (raw) {
      const o = JSON.parse(raw);
      if (o && typeof o.petasan === "boolean") {
        if (typeof o.banner !== "boolean") o.banner = true;
        return o;
      }
    }
  } catch (e) { /* KV rusak -> pakai default */ }
  // default: petasan & banner ON
  return { petasan: true, banner: true, updated: null };
}

// field yang tidak diubah (null) dipertahankan dari nilai lama
async function putGreeting(env, petasan, banner) {
  const t = nowJakarta();
  const old = await getGreeting(env);
  const o = {
    petasan: petasan === null ? old.petasan : !!petasan,
    banner: banner === null ? old.banner : !!banner,
    updated: `${t.date} ${t.time}`,
  };
  await env.CONFIG_KV.put(GREET_KEY, JSON.stringify(o));
  return o;
}


// ---------- pengolahan config ----------

const SCHEME_RE = /^[a-zA-Z][a-zA-Z0-9+.-]*:\/\//;
const SCHEME_FIND = /[a-zA-Z][a-zA-Z0-9+.-]*:\/\/\S*/;

// Ambil nama config dari fragment URI di akhir link.
// Contoh: "vless://uuid@host:443#Confix%20XL"  -> "Confix XL"
//         "vless://uuid@host:443#Confix_XL"   -> "Confix XL"
//         "vmess://(base64)#Jabar"            -> "Jabar"
// Kalau tidak ada fragment, balikkan "" (nama dibuat otomatis nanti).
function nameFromLink(link) {
  const m = String(link || "").match(/#([^#]*)$/);
  if (!m) return "";
  let raw = m[1];
  try { raw = decodeURIComponent(raw); } catch (e) { /* fragment mentah */ }
  raw = raw.replace(/[+_\s]+/g, " ").trim();
  return raw.slice(0, 60);
}

// Ambil baris-baris config dari teks bebas. Satu baris = satu config.
// Menerima: aptunnel://, 1ftunnel://, vless://, vmess://, trojan://, ss://,
// ssh://, http(s):// (subscription), dan baris lain yang memuat "://".
// DUKUNGAN NAMA (permintaan admin):
//   "Confix XL | vless://uuid@host:443?...#XL1"  -> nama "Confix XL"
//   "vless://uuid@host:443?...#Confix%20XL"      -> nama dari fragment URI
//   "vless://... | bebas kuota"                  -> link + catatan
//   "Confix XL | vless://... | bebas kuota"      -> nama + link + catatan
function extractEntries(text) {
  const out = [];
  const seen = new Set();
  for (let line of String(text ?? "").split(/\r?\n/)) {
    line = line.trim();
    if (!line) continue;
    let name = "", note = "", link = line;
    const parts = line.split("|").map(p => p.trim());
    // PEMAKAIAN (permintaan pemilik 2026-12-30: 'ada % agar tau banyak mana
    // yang di pake, jika pull berati 100% — dibatasi 100 orang setiap config'):
    // segmen terakhir "65/100" = used/quota (quota kosong -> 100 di makeEntry).
    // Dihapus dari catatan bila ada; contoh: "Nama | vless://.. | bebas kuota | 65/100"
    let used = null, quota = null;
    if (parts.length >= 2 && !SCHEME_RE.test(parts[parts.length - 1])) {
      const um = parts[parts.length - 1].match(/^(\d+)\s*\/\s*(\d+)$/);
      if (um) {
        used = parseInt(um[1], 10);
        quota = parseInt(um[2], 10);
        parts.pop();
        // link harus mengikuti parts yang sudah dipangkas (baris link-only
        // dgn "| 0/100" tidak boleh menyisakan segmen usage di link)
        if (parts.length >= 1) link = parts.join(" | ");
      }
    }
    if (parts.length >= 2) {
      const idx = parts.findIndex(p => SCHEME_RE.test(p));
      if (idx > 0) {
        // teks sebelum link = nama, teks sesudah link = catatan
        name = parts.slice(0, idx).join(" | ").trim();
        link = parts[idx];
        note = parts.slice(idx + 1).join(" | ").trim();
      } else if (idx === 0) {
        // link di awal, sisanya catatan
        link = parts[0];
        note = parts.slice(1).join(" | ").trim();
      }
    }
    // baris dengan awalan teks (mis. "config baru: vless://..") -> ambil dari skema
    const m = link.match(SCHEME_FIND);
    if (m && m.index > 0) link = link.slice(m.index);
    link = link.trim().replace(/^[`"'<\[]+/, "").replace(/[`"'>\]]+$/, "").trim();
    if (!SCHEME_RE.test(link)) continue;
    if (seen.has(link)) continue;
    seen.add(link);
    if (!name) name = nameFromLink(link);
    const ent = { name, link, note };
    if (used !== null) ent.used = used;
    if (quota !== null) ent.quota = quota;
    out.push(ent);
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

function makeEntry(list, ent) {
  const t = nowJakarta();
  // Prioritas nama: 1) nama dari pesan admin ("Nama | link")
  //                 2) nama di fragment URI link (#Nama)
  //                 3) otomatis "Config Admin #N (tanggal)"
  const name = (ent.name && ent.name.trim())
    || nameFromLink(ent.link)
    || `Config Admin #${nextNumber(list)} (${t.date})`;
  const entry = {
    name: name.trim().slice(0, 60),
    link: ent.link,
    date: t.date,
    note: ent.note || "Dikirim Admin via Bot",
  };
  // PEMAKAIAN opsional (permintaan pemilik 2026-12-30): "65/100" di pesan
  // admin — quota kosong -> batas bawaan 100 orang
  if (Number.isFinite(ent.used)) {
    entry.used = Math.max(0, ent.used);
    entry.quota = (Number.isFinite(ent.quota) && ent.quota > 0) ? ent.quota : 100;
  }
  return entry;
}

function addEntries(list, entries) {
  const existing = new Set(list.configs.map(c => c.link));
  let added = 0;
  for (const ent of entries) {
    if (existing.has(ent.link)) continue;
    existing.add(ent.link);
    list.configs.push(makeEntry(list, ent));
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
    const clean = {
      name: String(e.name || "").trim() || `Config Admin #${i + 1}`,
      link,
      date: String(e.date || "").trim() || nowJakarta().date,
      note: String(e.note || "").trim() || "Dikirim Admin via Bot",
    };
    // PEMAKAIAN opsional (permintaan pemilik 2026-12-30) — dipertahankan
    // agar tidak hilang saat daftar diganti lewat upload file JSON
    const used = parseInt(e.used, 10);
    const quota = parseInt(e.quota, 10);
    if (Number.isFinite(used) && used >= 0) {
      clean.used = used;
      clean.quota = (Number.isFinite(quota) && quota > 0) ? quota : 100;
    }
    cleaned.push(clean);
  }
  o.configs = cleaned;
  if (typeof o.updated !== "string" || !o.updated.trim()) o.updated = nowJakarta().date;
  return null;
}

// ---------- tampilan daftar config (/lihat) ----------
// (permintaan pemilik 2026-12-29: link config harus BISA DISALIN penuh —
//  tidak lagi dipotong "..." — dan kalau daftar kepanjangan, pakai tombol
//  halaman ⬅️ ➡️, bukan satu pesan raksasa)

// Satu entri: nomor, nama, catatan, info PEMAKAIAN (bila di-set admin),
// lalu LINK PENUH di dalam <code>.
// Di aplikasi Telegram, tap kotak kode -> "Copy Text" -> link penuh tersalin.
function cfgEntryHtml(i, c) {
  const u = parseInt(c.used, 10);
  const q0 = parseInt(c.quota, 10);
  const q = (Number.isFinite(q0) && q0 > 0) ? q0 : 100;
  const use = (Number.isFinite(u) && u >= 0)
    ? `\n    Kuota: <b>${u}/${q}</b> (${Math.round(u * 100 / q)}%)${u >= q ? " — PENUH" : ""}` : "";
  return `${i + 1}. <b>${esc(c.name)}</b>${c.note ? `\n    ${esc(c.note)}` : ""}${use}\n    <code>${esc(c.link)}</code>`;
}

// Bagi daftar jadi halaman: maks 6 config/halaman dan total ±3500 char
// (batas pesan Telegram 4096 char, jadi link sepanjang apa pun tetap aman).
function paginateConfigs(configs) {
  const MAX_ENTRIES = 6, MAX_CHARS = 3500;
  const pages = [];
  let cur = [], curLen = 0;
  for (let i = 0; i < configs.length; i++) {
    const t = cfgEntryHtml(i, configs[i]);
    if (cur.length && (cur.length >= MAX_ENTRIES || curLen + t.length > MAX_CHARS)) {
      pages.push(cur);
      cur = [];
      curLen = 0;
    }
    cur.push(t);
    curLen += t.length + 1;
  }
  if (cur.length) pages.push(cur);
  return pages;
}

// Teks + tombol halaman utk 1 halaman; page di-clamp ke rentang yang ada.
function renderConfigPage(list, page) {
  const pages = paginateConfigs(list.configs);
  if (!pages.length) return null;
  const p = Math.min(Math.max(page, 0), pages.length - 1);
  const text =
    `<b>Daftar config (${list.configs.length})</b>${pages.length > 1 ? ` — hal. ${p + 1}/${pages.length}` : ""}\n` +
    `${pages[p].join("\n")}\n\n` +
    `Terakhir diperbarui: ${esc(list.updated)}\n` +
    `&#128073; Tap link di dalam kotak untuk menyalin link <b>penuh</b>.`;
  let markup = null;
  if (pages.length > 1) {
    const nav = [];
    if (p > 0) nav.push({ text: "⬅️ Sebelumnya", callback_data: `cfgp:${p - 1}` });
    nav.push({ text: `${p + 1}/${pages.length}`, callback_data: "cfgp:noop" });
    if (p < pages.length - 1) nav.push({ text: "Berikutnya ➡️", callback_data: `cfgp:${p + 1}` });
    markup = { inline_keyboard: [nav] };
  }
  return { text, markup };
}

// ---------- perintah bot ----------

const HELP = [
  "<b>Bot Admin APTunnel</b>",
  "",
  "Kirim config untuk pengguna APK APTunnel:",
  "&#8226; Kirim/paste <b>link config langsung</b> (aptunnel://, vless://, vmess://, trojan://, ss://, ssh:// — satu per baris) -&gt; <b>ditambahkan</b> ke daftar.",
  "&#8226; <b>Kasih nama config</b>: <code>Nama | link</code> — satu per baris. Contoh:",
  "<code>Confix XL | vless://uuid@host:443?...#XL1</code>",
  "<code>ILFix | ssh://user:pass@host:22@ip:443</code>",
  "<code>Jabar | vmess://...</code>",
  "&#8226; Nama juga diambil otomatis dari nama di akhir link (tanda <code>#</code>, mis. <code>vless://...#Confix%20XL</code>). Tanpa nama -&gt; otomatis <i>Config Admin #N</i>.",
  "&#8226; Catatan (opsional): <code>Nama | link | bebas kuota</code>",
  "&#8226; <code>/tambah</code> + link -&gt; tambahkan.",
  "&#8226; <code>/ganti</code> + link -&gt; ganti seluruh daftar.",
  "&#8226; <code>/nama 2 Confix XL</code> -&gt; ganti nama config nomor 2.",
  "&#8226; <code>/kuota 5 65</code> -&gt; set KUOTA config #5 = 65/100 — batas <b>100 orang GLOBAL</b> untuk semua config (custom: <code>/kuota 5 65/150</code>; kosongkan: <code>/kuota 5 0</code>) — APK menampilkan persen + bar, 100% = penuh.",
  "&#8226; Saat kirim config, segmen terakhir boleh <code>65/100</code> -&gt; langsung terisi pemakaiannya (mis. <code>Nama | link | bebas kuota | 65/100</code>).",
  "&#8226; Kirim <b>file .json</b> berisi daftar lengkap -&gt; ganti seluruh daftar.",
  "&#8226; Kirim <b>file .txt</b> berisi link -&gt; tambahkan.",
  "&#8226; <code>/lihat</code> -&gt; lihat daftar saat ini (link ditampilkan <b>PENUH</b> &amp; bisa disalin — tap link di dalam kotak; kalau daftar panjang, pindah halaman dengan tombol ⬅️ ➡️).",
  "&#8226; <code>/hapus</code> -&gt; kosongkan daftar.",
  "&#8226; <code>/petasan_on</code> / <code>/petasan_off</code> -&gt; NYALAKAN/MATIKAN greeting Tahun Baru + petasan di Beranda APK.",
  "&#8226; <code>/petasan</code> -&gt; lihat status petasan.",
  "&#8226; <code>/banner_on</code> / <code>/banner_off</code> -&gt; NYALAKAN/MATIKAN banner Tahun Baru di Beranda (OFF = banner kembali semula).",
  "&#8226; <code>/banner</code> -&gt; lihat status banner Tahun Baru.",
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
        allowed_updates: ["message", "callback_query"],
        drop_pending_updates: true,
        ...(env.WEBHOOK_SECRET ? { secret_token: env.WEBHOOK_SECRET } : {}),
      });
      await reply(env, chatId, r.ok
        ? `Webhook terpasang otomatis:\n<code>${esc(r.result.url ?? origin + "/telegram")}</code>`
        : `Gagal setWebhook: ${esc(r.description || "?")}`);
      return;
    }

    case "/petasan_on": {
      const o = await putGreeting(env, true, null);
      await reply(env, chatId,
        `\uD83C\uDF86 Petasan &amp; greeting <b>Tahun Baru</b>: <b>NYALA</b>.\nGreeting tampil di Beranda setiap aplikasi dibuka.\n(berlaku untuk build APK yang sudah mendukung fitur ini; diubah: ${esc(o.updated)})`);
      return;
    }

    case "/petasan_off": {
      const o = await putGreeting(env, false, null);
      await reply(env, chatId,
        `\uD83D\uDD07 Petasan &amp; greeting <b>Tahun Baru</b>: <b>MATI</b>.\nGreeting tidak akan tampil lagi di Beranda.\n(berlaku untuk build APK yang sudah mendukung fitur ini; diubah: ${esc(o.updated)})`);
      return;
    }

    case "/petasan": {
      const o = await getGreeting(env);
      await reply(env, chatId,
        `Status petasan/greeting Tahun Baru: <b>${o.petasan ? "NYALA \uD83C\uDF86" : "MATI \uD83D\uDD07"}</b>${o.updated ? `\nTerakhir diubah: ${esc(o.updated)}` : ""}\n\nGanti dengan /petasan_on atau /petasan_off`);
      return;
    }

    case "/banner_on": {
      const o = await putGreeting(env, null, true);
      await reply(env, chatId,
        `\uD83C\uDF86 Banner <b>Tahun Baru</b> di Beranda: <b>NYALA</b>.\n(berlaku untuk build APK yang sudah mendukung fitur ini; diubah: ${esc(o.updated)})`);
      return;
    }

    case "/banner_off": {
      const o = await putGreeting(env, null, false);
      await reply(env, chatId,
        `\uD83D\uDD07 Banner <b>Tahun Baru</b> di Beranda: <b>MATI</b>.\nBanner Beranda kembali ke semula.\n(berlaku untuk build APK yang sudah mendukung fitur ini; diubah: ${esc(o.updated)})`);
      return;
    }

    case "/banner": {
      const o = await getGreeting(env);
      await reply(env, chatId,
        `Status banner Tahun Baru: <b>${o.banner ? "NYALA \uD83C\uDF86" : "MATI \uD83D\uDD07"}</b>${o.updated ? `\nTerakhir diubah: ${esc(o.updated)}` : ""}\n\nGanti dengan /banner_on atau /banner_off`);
      return;
    }

    case "/status": {
      const list = await getList(env);
      const wh = await tg(env, "getWebhookInfo");
      const url = wh.ok ? (wh.result.url || "(belum diset)") : "(gagal cek)";
      const au = wh.ok && Array.isArray(wh.result.allowed_updates) ? wh.result.allowed_updates.join(", ") : "(semua)";
      const pending = wh.ok ? (wh.result.pending_update_count ?? 0) : "?";
      const lastErr = wh.ok && wh.result.last_error_message ? `\nError terakhir: ${esc(wh.result.last_error_message)}` : "";
      const auWarn = wh.ok && !String(au).includes("callback_query") ? "\n⚠️ Tombol /lihat MATI — kirim /setup!" : "";
      await reply(env, chatId,
        `Webhook: <code>${esc(url)}</code>\nUpdates: ${esc(au)}${auWarn}\nPending: ${pending}${lastErr}\nConfig tersimpan: <b>${list.configs.length}</b>\nTerakhir diperbarui: ${esc(list.updated || "-")}`);
      return;
    }

    case "/lihat": {
      await ensureWebhookUpdates(env, request); // webhook lama -> tombol ⬅️➡️ langsung hidup
      const list = await getList(env);
      if (!list.configs.length) { await reply(env, chatId, "Daftar config <b>KOSONG</b>."); return; }
      const r = renderConfigPage(list, 0);
      await replyMarkup(env, chatId, r.text, r.markup);
      return;
    }

    case "/hapus": {
      await putList(env, emptyList());
      await reply(env, chatId, "Daftar config <b>dikosongkan</b>.");
      return;
    }

    case "/tambah":
    case "/ganti": {
      const entries = extractEntries(args);
      if (!entries.length) {
        await reply(env, chatId, `Tidak ada link valid di pesan. Contoh:\n<code>${cmd}\nConfix XL | vless://uuid@host:443?...#XL1\nILFix | ssh://user:pass@host:22@ip:443\nJabar | vmess://...</code>`);
        return;
      }
      let list = await getList(env);
      if (cmd === "/ganti") list = emptyList();
      const added = addEntries(list, entries);
      await putList(env, list);
      const names = entries.map(e => e.name || "(otomatis)").join(", ");
      await reply(env, chatId,
        `${cmd === "/ganti" ? "Daftar DIGANTI" : "Config DITAMBAHKAN"}: <b>${added}</b> baru (total ${list.configs.length}).\nNama: ${esc(names)}\nUpdate: ${esc(list.updated)} ${t.time ? "(" + t.time + " WIB)" : ""}\n\nAPK: buka <b>Config Otomatis</b> -&gt; tap <b>Perbarui</b>.`);
      return;
    }

    case "/nama": {
      const m = args.match(/^(\d+)\s+([\s\S]+)$/);
      if (!m) {
        await reply(env, chatId, `Cara pakai:\n<code>/nama 2 Confix XL</code>\n(nomor config dari /lihat, lalu nama baru)`);
        return;
      }
      const idx = parseInt(m[1], 10) - 1;
      const list = await getList(env);
      if (idx < 0 || idx >= list.configs.length) {
        await reply(env, chatId, `Config nomor <b>${esc(m[1])}</b> tidak ada. Daftar hanya berisi <b>${list.configs.length}</b> config — lihat /lihat.`);
        return;
      }
      const oldName = list.configs[idx].name;
      list.configs[idx].name = m[2].trim().slice(0, 60);
      await putList(env, list);
      await reply(env, chatId,
        `Config #${idx + 1} ganti nama:\n"${esc(oldName)}" -&gt; <b>"${esc(list.configs[idx].name)}"</b>\n\nAPK: buka <b>Config Otomatis</b> -&gt; tap <b>Perbarui</b>.`);
      return;
    }

    case "/pakai":
    case "/kuota": {
      // KUOTA CONFIG (permintaan pemilik 2026-12-30, revisi istilah 'bukan
      // pakai tapi kuota'): tiap config dibatasi 100 ORANG dan batas 100 ini
      // GLOBAL (bawaan semua config — tak perlu ditulis ulang tiap kali);
      // kalau satu config mau beda batas, tulis "terpakai/batas".
      //   /kuota 5 65      -> config #5: 65/100 (batas bawaan 100)
      //   /kuota 5 65/150  -> config #5: 65 dgn batas custom 150
      //   /kuota 5 0       -> kosongkan info kuota config #5
      // APK menampilkan persen + bar (100% = penuh, merah).
      const m = args.match(/^(\d+)\s+(\d+)(?:\s*\/\s*(\d+))?$/);
      if (!m) {
        await reply(env, chatId, `Cara pakai:\n<code>/kuota 5 65</code> -&gt; config #5 terpakai <b>65/100</b> (batas 100 otomatis)\n<code>/kuota 5 65/150</code> -&gt; batas custom <b>150</b>\n<code>/kuota 5 0</code> -&gt; kosongkan info kuota\nNomor config lihat di /lihat.`);
        return;
      }
      const idx = parseInt(m[1], 10) - 1;
      const list = await getList(env);
      if (idx < 0 || idx >= list.configs.length) {
        await reply(env, chatId, `Config nomor <b>${esc(m[1])}</b> tidak ada. Daftar hanya berisi <b>${list.configs.length}</b> config — lihat /lihat.`);
        return;
      }
      const used = parseInt(m[2], 10);
      const oldQuota = parseInt(list.configs[idx].quota, 10);
      const quota = m[3] ? parseInt(m[3], 10)
        : (Number.isFinite(oldQuota) && oldQuota > 0 ? oldQuota : 100);
      if (used < 0 || used > quota) {
        await reply(env, chatId, `Kuota terpakai harus 0..${quota}. Kalau mau naikkan batas: <code>/kuota ${m[1]} ${used}/${used}</code>`);
        return;
      }
      if (used === 0) {
        delete list.configs[idx].used;
        delete list.configs[idx].quota;
      } else {
        list.configs[idx].used = used;
        list.configs[idx].quota = quota;
      }
      await putList(env, list);
      const pct = used > 0 ? Math.round(used * 100 / quota) : 0;
      await reply(env, chatId,
        `Kuota config #${idx + 1} <b>"${esc(list.configs[idx].name)}"</b>: ${used === 0 ? "info <b>dikosongkan</b>" : `<b>${used}/${quota}</b> (${pct}%)${pct >= 100 ? " — <b>PENUH</b>" : ""}`}\n\nAPK: buka <b>Config Otomatis</b> -&gt; tap <b>Perbarui</b>.`);
      return;
    }
  }

  // bukan perintah -> anggap /tambah
  if (text.includes("://")) {
    const entries = extractEntries(text);
    const list = await getList(env);
    const added = addEntries(list, entries);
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

    // bukan .json -> perlakukan sebagai daftar link (baris "Nama | link" dipakai namanya)
    const entries = extractEntries(content);
    if (!entries.length) throw new Error("tidak ada link di file");
    const list = await getList(env);
    const added = addEntries(list, entries);
    await putList(env, list);
    await reply(env, chatId, `Config DITAMBAHKAN dari <b>${esc(name)}</b>: <b>${added}</b> baru (total ${list.configs.length}).`);
  } catch (e) {
    await reply(env, chatId, `Gagal memproses file: ${esc(e.message)}. Gunakan file .json berformat daftar config atau .txt berisi link.`);
  }
}

async function handleUpdate(env, request, update) {
  // tombol halaman daftar config (⬅️ ➡️) dari pesan /lihat
  if (update.callback_query) { await handleCallback(env, update.callback_query); return; }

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

// Tombol ⬅️ / ➡️ pada pesan /lihat: edit pesan yang sama ke halaman lain.
async function handleCallback(env, cb) {
  // hentikan "loading" di tombol apa pun hasilnya
  await tg(env, "answerCallbackQuery", { callback_query_id: cb.id });
  if (!env.BOT_TOKEN) return;
  const msg = cb.message;
  if (!msg || !msg.chat) return;
  const chatId = String(msg.chat.id);
  if (chatId !== String(env.ADMIN_ID || DEFAULT_ADMIN_ID)) return;
  const m = /^cfgp:(\d+|noop)$/.exec(String(cb.data || ""));
  if (!m || m[1] === "noop") return;
  const list = await getList(env);
  if (!list.configs.length) { await reply(env, chatId, "Daftar config <b>KOSONG</b> — kirim /lihat lagi."); return; }
  const r = renderConfigPage(list, parseInt(m[1], 10));
  const edited = await tg(env, "editMessageText", {
    chat_id: chatId,
    message_id: msg.message_id,
    text: r.text,
    parse_mode: "HTML",
    disable_web_page_preview: true,
    ...(r.markup ? { reply_markup: r.markup } : {}),
  });
  // pesan /lihat terlalu lama (>48 jam) atau sudah terhapus -> kirim ulang halamannya
  if (!edited.ok && /not found|can't be edited|MESSAGE_ID_INVALID/i.test(edited.description || "")) {
    await replyMarkup(env, chatId, r.text, r.markup);
  }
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

    // ---- endpoint APK: saklar greeting tahun baru (petasan) ----
    // dibaca NewYearGreeting setiap aplikasi dibuka:
    //   {"petasan": true|false, "updated": "YYYY-MM-DD HH:mm"|null}
    if (path === "/greeting" && request.method === "GET") {
      if (env.FETCH_KEY && url.searchParams.get("key") !== env.FETCH_KEY) {
        return jsonResp({ error: "key tidak valid" }, 403);
      }
      const g = await getGreeting(env);
      return jsonResp(g);
    }

    // ---- setWebhook otomatis ----
    if (path === "/setup" && request.method === "GET") {
      if (!env.BOT_TOKEN) {
        return htmlResp("<h1>BOT_TOKEN belum diset</h1><p>Jalankan: <code>wrangler secret put BOT_TOKEN</code></p>", 500);
      }
      const origin = url.origin;
      const r = await tg(env, "setWebhook", {
        url: `${origin}/telegram`,
        allowed_updates: ["message", "callback_query"],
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
<p>Format /config: <code>{"updated":"...","configs":[{"name","link","date","note","used?","quota?"}]}</code> (used/quota = info pemakaian opsional)</p>
</body></html>`);
    }

    return jsonResp({ error: "route tidak dikenal" }, 404);
  },
};
