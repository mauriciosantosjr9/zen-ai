import { createHash, timingSafeEqual } from "node:crypto";

export type Turn = { role: "user" | "assistant"; content: string };

/** Um provedor de IA. Para trocar (Gemini, OpenAI, local), basta implementar isto. */
export type Provider = (turns: Turn[]) => Promise<string>;

const MAX_TURNS = 20;
const MAX_CHARS = 4000;

export function authorized(header: string | null, expected: string | undefined): boolean {
  if (!expected || expected.length < 16 || !header?.startsWith("Bearer ")) return false;
  const digest = (value: string) => createHash("sha256").update(value).digest();
  return timingSafeEqual(digest(header.slice(7)), digest(expected));
}

export function parseTurns(body: unknown): Turn[] | null {
  const messages = (body as { messages?: unknown } | null)?.messages;
  if (!Array.isArray(messages) || messages.length === 0 || messages.length > MAX_TURNS) return null;
  const turns: Turn[] = [];
  for (const item of messages) {
    const { role, content } = (item ?? {}) as { role?: unknown; content?: unknown };
    if (role !== "user" && role !== "assistant") return null;
    if (typeof content !== "string" || !content.trim() || content.length > MAX_CHARS) return null;
    turns.push({ role, content });
  }
  // A conversa precisa comecar e terminar com uma fala do usuario.
  while (turns.length && turns[0].role !== "user") turns.shift();
  return turns.at(-1)?.role === "user" ? turns : null;
}

export async function handleChat(
  request: Request,
  token: string | undefined,
  provider: Provider,
): Promise<Response> {
  const fail = (status: number, error: string) => Response.json({ error }, { status });
  if (!token || token.length < 16) {
    return fail(503, "O servidor está sem o código de acesso (ZEN_ACCESS_TOKEN, 16 caracteres ou mais).");
  }
  if (!authorized(request.headers.get("authorization"), token)) {
    return fail(401, "Código de acesso inválido.");
  }
  const turns = parseTurns(await request.json().catch(() => null));
  if (!turns) return fail(400, "Pedido inválido.");
  try {
    return Response.json({ reply: await provider(turns) });
  } catch (error) {
    // Registra so o tipo e o status, nunca o conteudo da conversa.
    const { name, status } = error as { name?: string; status?: number };
    console.error("provider error", name, status);
    if (status === 401 || status === 403) return fail(502, "A chave da IA está ausente ou inválida no servidor.");
    if (status === 400) return fail(502, "A IA recusou o pedido. Confira o saldo e o modelo na conta.");
    if (status === 429) return fail(429, "Muitos pedidos. Aguarde um instante.");
    return fail(502, "A inteligência artificial não respondeu. Tente novamente.");
  }
}
