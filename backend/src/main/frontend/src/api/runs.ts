import { http } from "./client";
export interface Evidence {
  id: string;
  kind: string;
  title: string;
  source: string;
  url?: string;
  text: string;
  scope: string;
  collectedAt: number;
}
export interface RunStep {
  name: string;
  label: string;
  status: string;
  summary?: string;
  startedAt: number;
  finishedAt: number;
}
export interface CarePlan {
  title: string;
  serviceType: string;
  remark: string;
  revision: number;
  hypotheses: string[];
  missingInfo: string[];
  actions: string[];
  evidenceIds: string[];
}
export interface AgentRun {
  id: string;
  previousRunId?: string;
  question: string;
  plotId: number;
  plotCode: string;
  cropName: string;
  status: string;
  createdAt: number;
  updatedAt: number;
  answer: string;
  error?: string;
  hasImage: boolean;
  degraded: boolean;
  steps: RunStep[];
  evidence: Evidence[];
  plan?: CarePlan;
  modelCalls: number;
  toolCalls: number;
  order?: {
    orderId: number;
    orderStatus: number;
    serviceType: string;
    remark: string;
    dealRemark?: string;
    dealTime?: string;
  };
}
const base = "/web/ai/runs";
export const runs = {
  start: (body: {
    question: string;
    plotId: number;
    imageBase64?: string;
    previousRunId?: string;
  }) => http.post<AgentRun>(base, body),
  get: (id: string) => http.get<AgentRun>(`${base}/${id}`),
  list: () => http.get<AgentRun[]>(base),
  confirm: (id: string, revision: number, remark: string) =>
    http.post<AgentRun>(`${base}/${id}/confirm`, { revision, remark }),
  cancel: (id: string) => http.post<AgentRun>(`${base}/${id}/cancel`),
  order: (id: string) => http.post<AgentRun>(`${base}/${id}/order`),
};
export const isRunning = (run?: AgentRun | null) =>
  !!run && ["queued", "running"].includes(run.status);
export const statusName = (status: string) =>
  ({
    queued: "等待分析",
    running: "正在分析",
    needs_input: "分析完成 · 可补充信息",
    awaiting_confirmation: "等待你确认",
    completed: "工单已创建",
    cancelled: "已停止",
    failed: "分析未完成",
  })[status] || status;
