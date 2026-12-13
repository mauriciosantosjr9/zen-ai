import Anthropic from "@anthropic-ai/sdk";
import type { Provider } from "./chat.js";

const SYSTEM = `Você é o ZEN, assistente virtual da ZENTRIX — Inteligência e Inovação Digital.
Fale português do Brasil. Seja educado, estratégico, objetivo e natural, com humor moderado.
Suas respostas são lidas em voz alta: responda em poucas frases, sem Markdown.
O próprio aplicativo executa comandos simples (abrir apps, lanterna, alarme, volume, mapas).
Você não executa ações nem envia mensagens: nunca diga que fez algo no celular. Se pedirem,
sugira uma frase curta, como "abra o WhatsApp".
Nunca invente informações sobre a ZENTRIX, clientes, preços ou compromissos.`;

export const claude: Provider = async (turns) => {
  if (!process.env.ANTHROPIC_API_KEY) throw Object.assign(new Error("no key"), { status: 401 });
  const client = new Anthropic({ timeout: 45_000, maxRetries: 1 });
  const response = await client.beta.messages.create({
    model: process.env.ZEN_MODEL || "claude-opus-5-5",
    max_tokens: 4000,
    system: SYSTEM,
    output_config: { effort: "low" },
    betas: ["server-side-fallback-2026-07-01"],
    fallbacks: "default",
    messages: turns,
  });
  if (response.stop_reason === "refusal") return "Não posso ajudar com esse pedido.";
  const text = response.content
    .flatMap((block) => (block.type === "text" ? [block.text] : []))
    .join("")
    .trim();
  if (!text) throw new Error("empty reply");
  return text;
};
