import { http } from "./client";
export interface Evidence {
  publishedAt?: string;
  reviewedAt?: string;
  applicabilityNotes?: string[];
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
  purpose?: string;
  evidenceIds?: string[];
  name: string;
  label: string;
  status: string;
  summary?: string;
  startedAt: number;
  finishedAt: number;
}
export interface CarePlan {
  purpose?: "management" | "observation";
  prerequisites?: string[];
  facts?: string[];
  whenToReview?: string;
  seekHelpIf?: string;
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
  contextChanged?: boolean;
  contextNotice?: string;
  actionRecords?: ActionRecord[];
  reviewReminderAt?: number;
  photosComparable?: boolean;
  photoComparisonNote?: string;
  photoQuality?: { status: string; observation: string; retake: string[] };
  adviceBasis?: {
    items: {
      suggestion: string;
      applicability: string;
      reason: string;
      conflict: string;
      verify: string;
      evidenceIds: string[];
    }[];
    missingConditions: string[];
  };
  inputTokens?: number;
  outputTokens?: number;
  usageAvailable?: boolean;
  careSavedAt?: number;
  careNote?: string;
  retrievals?: {
    outcome?: "cloud" | "local" | "local_fallback" | "empty";
    fallback?: boolean;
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
  mode?: "diagnosis" | "planting" | "review";
  feedback?: InspectionFeedback;
  review?: ReviewAssessment;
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
export interface ActionRecord {
  submissionId: string;
  actionIndex: number;
  action: string;
  result: "done" | "partial" | "not_done";
  note: string;
  observedAt: number;
  submittedAt: number;
}
export interface ActionInput {
  submissionId: string;
  actionIndex: number;
  result: "done" | "partial" | "not_done";
  note: string;
  observedAt: number;
}
export interface ObservationInput {
  observedAt: number;
  symptomPart: string;
  rootZone: string;
  pestSigns: string;
  trend: string;
  notes: string;
  checks: { index: number; result: string; note: string }[];
}
export interface PhotoInput {
  base64: string;
  angle: string;
  capturedAt: number;
}
export interface InspectionPhoto {
  quality?: { status: string; observation: string; retake: string[] };
  id: string;
  angle: string;
  capturedAt: number;
  receivedAt: number;
}
export interface InspectionFeedback extends Omit<ObservationInput, "checks"> {
  submittedAt: number;
  checks: { action: string; result: string; note: string }[];
  photos: InspectionPhoto[];
  priorHypotheses: string[];
}
export interface ReviewAssessment {
  actionReviews?: {
    previousAction: string;
    observation: string;
    decision: string;
    nextAction: string;
    reason: string;
    evidenceIds: string[];
  }[];
  changes?: string[];
  whenToReview?: string;
  facts: string[];
  hypotheses: {
    hypothesis: string;
    status: string;
    reason: string;
    evidenceIds: string[];
  }[];
  missingInfo: string[];
  nextActions: string[];
  escalation: string[];
  evidenceIds: string[];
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
  startedAt?: number;
  note?: string;
}
const base = "/web/ai/runs";
export const runs = {
  dueReminders: () =>
    http.get<{ id: string; plotId: number; plotCode: string; dueAt: number }[]>(
      `${base}/due-reminders`,
    ),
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
  recordAction: (id: string, input: ActionInput) =>
    http.post<AgentRun>(`${base}/${id}/actions`, input),
  remind: (id: string, dueAt: number) =>
    http.post<AgentRun>(`${base}/${id}/reminder`, { dueAt }),
  list: () => http.get<AgentRun[]>(base),
  remove: (id: string) => http.delete<string[]>(`${base}/${id}`),
  confirm: (id: string, revision: number, remark: string) =>
    http.post<AgentRun>(`${base}/${id}/confirm`, { revision, remark }),
  saveCare: (id: string, revision: number, remark: string) =>
    http.post<AgentRun>(`${base}/${id}/care`, { revision, remark }),
  cancel: (id: string) => http.post<AgentRun>(`${base}/${id}/cancel`),
  confirmPlanting: (
    id: string,
    body: { revision: number; cropId: number; note: string },
  ) => http.post<AgentRun>(`${base}/${id}/planting/confirm`, body),
  startPlanting: (id: string, body: { revision: number; occurredAt: number }) =>
    http.post<AgentRun>(`${base}/${id}/planting/start`, body),
  order: (id: string) => http.post<AgentRun>(`${base}/${id}/order`),
  timeline: (plotId: number) =>
    http.get<AgentRun[]>(`${base}/plot/${plotId}/timeline`),
  submitObservation: (
    source: AgentRun,
    submissionId: string,
    observation: ObservationInput,
    photos: PhotoInput[],
  ) =>
    http.post<AgentRun>(base, {
      mode: "review",
      question:
        "请结合本轮现场记录和照片复核原有判断，说明新增事实、假设变化、局限与下一步。",
      plotId: source.plotId,
      previousRunId: source.id,
      submissionId,
      observation,
      photos,
    }),
  retryReview: (id: string) =>
    http.post<AgentRun>(`${base}/${id}/retry-review`),
};
export const isRunning = (run?: AgentRun | null) =>
  !!run && ["queued", "running"].includes(run.status);
export const statusName = (status: string) =>
  ({
    queued: "等待分析",
    running: "正在分析",
    needs_input: "分析完成 · 可补充信息",
    awaiting_confirmation: "观察清单待保存",
    care_saved: "我的观察清单已保存",
    completed: "工单已创建",
    cancelled: "已停止",
    failed: "分析未完成",
    review_ready: "复核建议已生成",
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
