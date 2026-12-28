// Teste local do Worker com um KV de mentira: node server/plag-top/test.mjs
import worker from "./worker.js";
import assert from "node:assert/strict";

class FakeKV {
  constructor() { this.m = new Map(); this.lists = 0; }
  async get(k) { return this.m.has(k) ? this.m.get(k).value : null; }
  async getWithMetadata(k) { const e = this.m.get(k); return e ? { value: e.value, metadata: e.metadata } : { value: null, metadata: null }; }
  async put(k, value, opts = {}) { this.m.set(k, { value, metadata: opts.metadata ?? null }); }
  async delete(k) { this.m.delete(k); }
  async list({ prefix = "" } = {}) {
    this.lists++;
    const keys = [...this.m.entries()].filter(([k]) => k.startsWith(prefix)).map(([name, e]) => ({ name, metadata: e.metadata }));
    return { keys, list_complete: true };
  }
}

const env = { TOP: new FakeKV(), ADMIN_TOKEN: "segredo-de-teste" };
let ip = 0;
async function call(method, path, body, extraHeaders = {}) {
  ip++;
  const res = await worker.fetch(new Request("https://x.test" + path, {
    method, body: body ? JSON.stringify(body) : undefined,
    headers: { "cf-connecting-ip": "10.0.0." + (ip % 250), ...extraHeaders },
  }), env);
  return { status: res.status, body: await res.json() };
}
const proofA = "a".repeat(64), proofB = "b".repeat(64);

// 1. relatório novo e Top
let r = await call("POST", "/v1/report", { name: "PedznbPK", type: "offline", seconds: 7200, days: 2 });
assert.equal(r.status, 200); assert.equal(r.body.seconds, 7200);
r = await call("POST", "/v1/report", { name: "Dubizao", type: "microsoft", seconds: 3600, days: 1 });
assert.equal(r.status, 200);
r = await call("GET", "/v1/top");
assert.equal(r.body.players.length, 2);
assert.equal(r.body.players[0].name, "PedznbPK");

// 2. validações
assert.equal((await call("POST", "/v1/report", { name: "a b", seconds: 1, days: 1 })).body.error, "bad_name");
assert.equal((await call("POST", "/v1/report", { name: "Teste", seconds: -5, days: 1 })).body.error, "bad_numbers");
assert.equal((await call("POST", "/v1/report", { name: "Teste", seconds: "x", days: 1 })).body.error, "bad_numbers");
assert.equal((await call("POST", "/v1/report", { name: "Teste", seconds: 1, days: 1, proof: "zz" })).body.error, "bad_proof");

// 3. primeiro relatório muito alto é cortado em 90 dias
r = await call("POST", "/v1/report", { name: "Trapaca", type: "offline", seconds: 9e9, days: 9000 });
assert.equal(r.body.seconds, 90 * 86400);

// 4. outro relatório logo em seguida é recusado (5 min); depois dos 5 min o tempo só sobe na velocidade do relógio
assert.equal((await call("POST", "/v1/report", { name: "Trapaca", seconds: 9e9, days: 9000 })).body.error, "too_soon");
const meta = env.TOP.m.get("p:trapaca").metadata; meta.u -= 3600 * 1000; // faz de conta que passou 1 hora
r = await call("POST", "/v1/report", { name: "Trapaca", seconds: 9e9, days: 9000 });
assert.equal(r.body.seconds, 90 * 86400 + 3600 + 600);

// 5. o tempo não cai por relatório de outro aparelho
env.TOP.m.get("p:dubizao").metadata.u -= 3600 * 1000;
r = await call("POST", "/v1/report", { name: "Dubizao", type: "microsoft", seconds: 10, days: 1 });
assert.equal(r.body.seconds, 3600);

// 6. apelido protegido (claim)
assert.equal((await call("GET", "/v1/claim?name=PedznbPK")).body.claimed, false);
assert.equal((await call("POST", "/v1/claim", { name: "PedznbPK", proof: proofA })).body.claimed, true);
assert.equal((await call("GET", "/v1/claim?name=pedznbpk")).body.claimed, true);
assert.equal((await call("POST", "/v1/claim", { name: "pedznbpk", proof: proofB })).status, 403);
assert.equal((await call("POST", "/v1/claim", { name: "PedznbPK", proof: proofA })).status, 200);
assert.ok(![...env.TOP.m.values()].some((e) => e.value === proofA), "a prova não pode ficar guardada em texto puro");

// 7. relatório de apelido protegido: sem prova ou com prova errada é recusado
env.TOP.m.get("p:pedznbpk").metadata.u -= 3600 * 1000;
assert.equal((await call("POST", "/v1/report", { name: "PedznbPK", seconds: 9000, days: 2 })).body.error, "nickname_protected");
assert.equal((await call("POST", "/v1/report", { name: "PedznbPK", seconds: 9000, days: 2, proof: proofB })).status, 403);
r = await call("POST", "/v1/report", { name: "PedznbPK", seconds: 9000, days: 2, proof: proofA });
assert.equal(r.status, 200);

// 8. conferir senha
r = await call("POST", "/v1/verify", { name: "PedznbPK", proof: proofA });
assert.deepEqual([r.body.claimed, r.body.valid], [true, true]);
r = await call("POST", "/v1/verify", { name: "PedznbPK", proof: proofB });
assert.deepEqual([r.body.claimed, r.body.valid], [true, false]);
r = await call("POST", "/v1/verify", { name: "SemSenha", proof: proofB });
assert.deepEqual([r.body.claimed, r.body.valid], [false, true]);

// 9. tentativas demais de senha
let blocked = false;
for (let i = 0; i < 15; i++) {
  const x = await call("POST", "/v1/verify", { name: "PedznbPK", proof: proofB });
  if (x.status === 429) { blocked = true; break; }
}
assert.ok(blocked, "devia limitar as tentativas");

// 10. desfazer o claim só com a prova certa
assert.equal((await call("POST", "/v1/unclaim", { name: "PedznbPK", proof: proofB })).status, 403);
assert.equal((await call("POST", "/v1/unclaim", { name: "PedznbPK", proof: proofA })).status, 200);
assert.equal((await call("GET", "/v1/claim?name=PedznbPK")).body.claimed, false);

// 11. admin
assert.equal((await call("POST", "/v1/admin/remove", { name: "Trapaca" })).status, 401);
assert.equal((await call("POST", "/v1/admin/remove", { name: "Trapaca" }, { authorization: "Bearer errado" })).status, 401);
assert.equal((await call("POST", "/v1/admin/remove", { name: "Trapaca" }, { authorization: "Bearer segredo-de-teste" })).status, 200);
r = await call("GET", "/v1/top");
assert.ok(r.body.players.every((p) => p.name !== "Trapaca"));

// 12. cache do Top (uma listagem para vários pedidos) e corpo grande
const before = env.TOP.lists;
await call("GET", "/v1/top"); await call("GET", "/v1/top");
assert.equal(env.TOP.lists, before);
assert.equal((await call("POST", "/v1/report", { name: "Grande", pad: "x".repeat(5000) })).status, 413);
assert.equal((await call("GET", "/nada")).status, 404);
console.log("OK: todos os testes do servidor passaram");
