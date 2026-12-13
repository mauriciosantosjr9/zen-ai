import { handleChat } from "../lib/chat.js";
import { claude } from "../lib/claude.js";

export function POST(request: Request): Promise<Response> {
  return handleChat(request, process.env.ZEN_ACCESS_TOKEN, claude);
}
