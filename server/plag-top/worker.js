/*
 * Plag Launcher - servidor do Top (Cloudflare Worker + KV). Licença GPL-3.0, como o resto do projeto.
 *
 * O que ele guarda (nada além disto):
 *   p:<apelido em minúsculas>  -> metadata { n: apelido, t: tipo da conta, s: segundos jogados, d: dias jogados, u: última vez }
 *   c:<apelido em minúsculas>  -> SHA-256 da "prova" da senha (a prova é um PBKDF2 feito no celular; a senha nunca chega aqui)
 *
 * Limites honestos: não existe login de verdade em conta offline, então o Top é "palavra de honra" com travas:
 *  - o tempo de um jogador só pode subir na velocidade do relógio (mais uma folga de 10 minutos);
 *  - um apelido com senha (claim) só aceita relatório de quem tem a prova;
 *  - o plano grátis do KV tem poucas gravações por dia (1000), por isso o app manda 1 relatório a cada 6 horas.
 */

const NAME_RE = /^[A-Za-z0-9_]{3,16}$/;
const PROOF_RE = /^[0-9a-f]{64}$/;
const TYPES = new Set(["offline", "microsoft", "tokiauth", "other"]);
const MAX_FIRST_SECONDS = 90 * 86400; // primeiro relatório de um apelido: no máximo 90 dias
const SLACK_SECONDS = 600; // folga sobre o relógio
const MIN_REPORT_GAP_MS = 5 * 60 * 1000; // no mínimo 5 minutos entre relatórios do mesmo apelido
const TOP_CACHE_MS = 5 * 60 * 1000;
const TOP_LIMIT = 100;
const MAX_BODY = 2048;

const headers = {
  "content-type": "application/json; charset=utf-8",
  "cache-control": "no-store",
  "access-control-allow-origin": "*",
  "access-control-allow-headers": "content-type, authorization",
  "access-control-allow-methods": "GET, POST, OPTIONS",
};

function json(obj, status = 200, extra = {}) {
  return new Response(JSON.stringify(obj), { status, headers: { ...headers, ...extra } });
}

// ---- limite de pedidos por IP (melhor esforço: vale por instância do Worker) ----
const hits = new Map();
function limited(key, max, windowMs = 60_000) {
  const now = Date.now();
  const entry = hits.get(key);
  if (!entry || now - entry.at > windowMs) {
    hits.set(key, { at: now, n: 1 });
    if (hits.size > 5000) for (const k of hits.keys()) { hits.delete(k); if (hits.size < 2500) break; }
    return false;
  }
  entry.n += 1;
  return entry.n > max;
}

async function sha256(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

async function readBody(request) {
  const text = await request.text();
  if (text.length > MAX_BODY) throw new HttpError(413, "body_too_big");
  try {
    const body = JSON.parse(text);
    if (!body || typeof body !== "object") throw 0;
    return body;
  } catch {
    throw new HttpError(400, "bad_json");
  }
}

class HttpError extends Error {
  constructor(status, code) {
    super(code);
    this.status = status;
    this.code = code;
  }
}

function cleanName(value) {
  if (typeof value !== "string" || !NAME_RE.test(value)) throw new HttpError(400, "bad_name");
  return value;
}

function cleanProof(value, required) {
  if (value === undefined || value === null || value === "") {
    if (required) throw new HttpError(400, "bad_proof");
    return null;
  }
  if (typeof value !== "string" || !PROOF_RE.test(value)) throw new HttpError(400, "bad_proof");
  return value;
}

async function claimOf(env, lname) {
  return env.TOP.get("c:" + lname);
}

async function proofMatches(env, lname, proof) {
  const stored = await claimOf(env, lname);
  if (stored === null) return null; // sem claim
  if (!proof) return false;
  return timingSafeEqual(stored, await sha256(proof));
}

// ---- rotas ----
async function report(request, env) {
  const body = await readBody(request);
  const name = cleanName(body.name);
  const lname = name.toLowerCase();
  const type = TYPES.has(body.type) ? body.type : "other";
  const seconds = Math.floor(Number(body.seconds));
  const days = Math.floor(Number(body.days));
  if (!Number.isFinite(seconds) || seconds < 0 || !Number.isFinite(days) || days < 0) throw new HttpError(400, "bad_numbers");
  const proof = cleanProof(body.proof, false);

  const owned = await proofMatches(env, lname, proof);
  if (owned === false) throw new HttpError(403, "nickname_protected");

  const now = Date.now();
  const { metadata: old } = await env.TOP.getWithMetadata("p:" + lname);
  let s = seconds;
  let d = Math.min(days, 3660);
  if (old) {
    if (now - old.u < MIN_REPORT_GAP_MS) throw new HttpError(429, "too_soon");
    const room = Math.floor((now - old.u) / 1000) + SLACK_SECONDS;
    s = Math.min(s, old.s + room);
    // não deixa o valor cair por relatório de outro aparelho: guarda o maior
    s = Math.max(s, old.s);
    d = Math.max(Math.min(d, old.d + Math.ceil((now - old.u) / 86400000) + 1), old.d);
  } else {
    s = Math.min(s, MAX_FIRST_SECONDS);
    d = Math.min(d, Math.ceil(MAX_FIRST_SECONDS / 86400));
  }
  await env.TOP.put("p:" + lname, "1", { metadata: { n: name, t: type, s, d, u: now } });
  return json({ ok: true, seconds: s, days: d });
}

let topCache = { at: 0, rows: [] };
async function top(env) {
  const now = Date.now();
  if (now - topCache.at > TOP_CACHE_MS) {
    const rows = [];
    let cursor;
    do {
      const page = await env.TOP.list({ prefix: "p:", limit: 1000, cursor });
      for (const key of page.keys) {
        const m = key.metadata;
        if (m && typeof m.n === "string") rows.push({ name: m.n, type: m.t, seconds: m.s, days: m.d, updated: m.u });
      }
      cursor = page.list_complete ? undefined : page.cursor;
    } while (cursor);
    rows.sort((a, b) => b.seconds - a.seconds);
    topCache = { at: now, rows: rows.slice(0, 500) };
  }
  return json({ ok: true, updated: topCache.at, players: topCache.rows.slice(0, TOP_LIMIT) }, 200, {
    "cache-control": "public, max-age=120",
  });
}

async function claimStatus(env, url) {
  const name = cleanName(url.searchParams.get("name"));
  return json({ ok: true, claimed: (await claimOf(env, name.toLowerCase())) !== null });
}

async function claim(request, env) {
  const body = await readBody(request);
  const name = cleanName(body.name);
  const lname = name.toLowerCase();
  const proof = cleanProof(body.proof, true);
  const owned = await proofMatches(env, lname, proof);
  if (owned === false) throw new HttpError(403, "nickname_protected");
  if (owned === null) await env.TOP.put("c:" + lname, await sha256(proof));
  return json({ ok: true, claimed: true });
}

async function verify(request, env, ip) {
  const body = await readBody(request);
  const name = cleanName(body.name);
  const lname = name.toLowerCase();
  const proof = cleanProof(body.proof, true);
  // tentativas de senha: poucas por minuto, por apelido e por IP
  if (limited("v:" + lname, 10) || limited("vi:" + ip + lname, 6)) throw new HttpError(429, "too_many_tries");
  const owned = await proofMatches(env, lname, proof);
  return json({ ok: true, claimed: owned !== null, valid: owned !== false });
}

async function unclaim(request, env) {
  const body = await readBody(request);
  const name = cleanName(body.name);
  const lname = name.toLowerCase();
  const proof = cleanProof(body.proof, true);
  const owned = await proofMatches(env, lname, proof);
  if (owned === false) throw new HttpError(403, "nickname_protected");
  if (owned === true) await env.TOP.delete("c:" + lname);
  return json({ ok: true, claimed: false });
}

// só o dono do servidor: tira um jogador do Top (precisa do segredo ADMIN_TOKEN do Worker)
async function adminRemove(request, env) {
  const auth = request.headers.get("authorization") || "";
  if (!env.ADMIN_TOKEN || !timingSafeEqual(auth, "Bearer " + env.ADMIN_TOKEN)) throw new HttpError(401, "unauthorized");
  const body = await readBody(request);
  const lname = cleanName(body.name).toLowerCase();
  await env.TOP.delete("p:" + lname);
  if (body.claim === true) await env.TOP.delete("c:" + lname);
  topCache = { at: 0, rows: [] };
  return json({ ok: true });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const ip = request.headers.get("cf-connecting-ip") || "local";
    try {
      if (request.method === "OPTIONS") return json({});
      if (limited("ip:" + ip, request.method === "GET" ? 120 : 40)) throw new HttpError(429, "slow_down");
      const get = request.method === "GET";
      const post = request.method === "POST";
      if (url.pathname === "/" && get) return json({ ok: true, name: "plag-top", version: 1 });
      if (url.pathname === "/v1/top" && get) return await top(env);
      if (url.pathname === "/v1/claim" && get) return await claimStatus(env, url);
      if (url.pathname === "/v1/claim" && post) return await claim(request, env);
      if (url.pathname === "/v1/verify" && post) return await verify(request, env, ip);
      if (url.pathname === "/v1/unclaim" && post) return await unclaim(request, env);
      if (url.pathname === "/v1/report" && post) return await report(request, env);
      if (url.pathname === "/v1/admin/remove" && post) return await adminRemove(request, env);
      throw new HttpError(404, "not_found");
    } catch (e) {
      if (e instanceof HttpError) return json({ ok: false, error: e.code }, e.status);
      return json({ ok: false, error: "server_error" }, 500);
    }
  },
};
