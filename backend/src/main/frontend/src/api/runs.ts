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
  documentId?: string;
  page?: string;
  retrievalScore?: number;
  retrievalStatus?: string;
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
  retrievals?: {
    query: string;
    status: string;
    method: string;
    elapsedMs: number;
    matchCount: number;
    evidenceIds: string[];
  }[];
  followUps?: FollowUp[];
  answers?: Record<string, string>;
  changes?: string[];
  mode?: "diagnosis" | "planting";
  plantingConditions?: PlantingConditions;
  planting?: PlantingProposal;
  id: string;
  previousRunId?: string;
  question: string;
  plotId: number | null;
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
export interface FollowUp {
  id: string;
  question: string;
  reason: string;
  field?: keyof Omit<PlantingConditions, "area"> | "";
  options: string[];
}
export interface PlantingConditions {
  region: string;
  season: string;
  soil: string;
  irrigation: string;
  previousCrop: string;
  goal: string;
  area: number;
}
export interface PlantingPreview {
  runId: string;
  cropId: number;
  cropName: string;
  plotId: number | null;
  saved: boolean;
}
export interface CropCandidate {
  cropId: number;
  cropName: string;
  reason: string;
  conditions: string[];
  risks: string[];
  evidenceIds: string[];
}
export interface PlantingProposal {
  revision: number;
  candidates: CropCandidate[];
  missingInfo: string[];
  selectedCropId?: number;
  savedAt?: number;
  note?: string;
}
const base = "/web/ai/runs";
export const runs = {
  start: (body: {
    question: string;
    plotId: number | null;
    mode?: "planting";
    plantingConditions?: PlantingConditions;
    imageBase64?: string;
    previousRunId?: string;
    answers?: Record<string, string>;
  }) => http.post<AgentRun>(base, body),
  get: (id: string) => http.get<AgentRun>(`${base}/${id}`),
  list: () => http.get<AgentRun[]>(base),
  confirm: (id: string, revision: number, remark: string) =>
    http.post<AgentRun>(`${base}/${id}/confirm`, { revision, remark }),
  cancel: (id: string) => http.post<AgentRun>(`${base}/${id}/cancel`),
  confirmPlanting: (
    id: string,
    body: { revision: number; cropId: number; note: string },
  ) => http.post<AgentRun>(`${base}/${id}/planting/confirm`, body),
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
    planting_review: "待确认种植规划",
    planting_saved: "种植规划已保存",
  })[status] || status;

/** Real server snapshots containing provider text deltas; fall back to polling on unsupported connections. */
export function observeRun(
  id: string,
  update: (run: AgentRun) => void,
  fallback: () => void,
) {
  const source = new EventSource(`${base}/${encodeURIComponent(id)}/events`);
  source.addEventListener("snapshot", (event) => {
    try {
      const run = JSON.parse((event as MessageEvent).data) as AgentRun;
      if (run.id !== id) throw new Error("wrong task");
      update(run);
      if (!isRunning(run)) source.close();
    } catch {
      source.close();
      fallback();
    }
  });
  source.onerror = () => {
    source.close();
    fallback();
  };
  return () => source.close();
}
