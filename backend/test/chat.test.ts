import assert from "node:assert/strict";
import { test } from "node:test";
import { handleChat, parseTurns, type Provider } from "../lib/chat.js";

const token = "segredo-de-teste-123456";
const echo: Provider = async (turns) => `ouvi: ${turns.at(-1)!.content}`;
const post = (body: unknown, auth = `Bearer ${token}`) =>
  new Request("https://zen.test/api/chat", {
    method: "POST",
    headers: { authorization: auth },
    body: JSON.stringify(body),
  });
const hello = { messages: [{ role: "user", content: "oi" }] };

test("responde com o codigo certo", async () => {
  const response = await handleChat(post(hello), token, echo);
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { reply: "ouvi: oi" });
});

test("recusa codigo errado ou servidor sem codigo", async () => {
  assert.equal((await handleChat(post(hello, "Bearer errado"), token, echo)).status, 401);
  assert.equal((await handleChat(post(hello), undefined, echo)).status, 503);
  assert.equal((await handleChat(post(hello, "Bearer curto"), "curto", echo)).status, 503);
});

test("valida o historico", () => {
  assert.equal(parseTurns(null), null);
  assert.equal(parseTurns({ messages: [] }), null);
  assert.equal(parseTurns({ messages: [{ role: "system", content: "x" }] }), null);
  assert.equal(parseTurns({ messages: [{ role: "user", content: "a".repeat(4001) }] }), null);
  const turns = parseTurns({
    messages: [{ role: "assistant", content: "antiga" }, { role: "user", content: "oi" }],
  });
  assert.equal(turns?.length, 1);
});

test("falha do provedor nao vaza detalhes", async () => {
  const broken: Provider = async () => {
    throw new Error("detalhe interno");
  };
  const response = await handleChat(post(hello), token, broken);
  assert.equal(response.status, 502);
  assert.doesNotMatch(await response.text(), /detalhe/);
});
