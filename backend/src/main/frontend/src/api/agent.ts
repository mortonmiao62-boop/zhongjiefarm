import { http } from "./client";

export interface ChatMessage {
  role: "user" | "assistant";
  content: string;
}

export interface ToolStep {
  name: string;
  args: string;
  ok: boolean;
  summary: string;
}

export interface AgentReply {
  answer: string;
  steps: ToolStep[];
  degraded: boolean;
}

/** AI 农事管家对话（多轮 + 工具调用） */
export async function chat(messages: ChatMessage[]): Promise<AgentReply> {
  return http.post<AgentReply>("/web/ai/agent", { messages });
}
