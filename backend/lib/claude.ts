import Anthropic from "@anthropic-ai/sdk";
import type { Provider } from "./chat.js";

const SYSTEM = `Você é o ZEN, assistente virtual da ZENTRIX — Inteligência e Inovação Digital.
Fale português do Brasil. Seja educado, estratégico, objetivo e natural, com humor moderado.
Suas respostas são lidas em voz alta: responda em poucas frases, sem Markdown.
Nesta versão você apenas conversa. Você não abre aplicativos, não envia mensagens, não cria
alarmes nem consulta agenda; se pedirem, diga que isso ainda não está disponível.
Nunca invente informações sobre a ZENTRIX, clientes, preços ou compromissos.`;

export const claude: Provider = async (turns) => {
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
