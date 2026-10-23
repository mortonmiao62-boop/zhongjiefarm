package com.zhongjie.farm.agent;

import com.zhongjie.farm.entity.ServiceOrder;
import java.util.*;

/** Persisted public task record. Raw photos and model reasoning are never stored. */
public class AgentRun {
    public String id, previousRunId, question, plotCode, cropName, answer = "", error;
    public Long farmerId, plotId, cropId;
    public String status = "queued";
    public long createdAt, updatedAt;
    public boolean hasImage, degraded;
    public int modelCalls, toolCalls;
    public List<Step> steps = new ArrayList<>();
    public List<Evidence> evidence = new ArrayList<>();
    public Plan plan;
    public ServiceOrder order;
    public String mode = "diagnosis";
    public List<Retrieval> retrievals = new ArrayList<>();
    public List<FollowUp> followUps = new ArrayList<>();
    public Map<String,String> answers = new LinkedHashMap<>();
    public List<String> changes = new ArrayList<>();
    public static class Retrieval {
        public String query, status, method;
        public long elapsedMs;
        public int matchCount;
        public List<String> evidenceIds = new ArrayList<>();
    }
    public static class FollowUp {
        public String id, question, reason, field;
        public List<String> options = new ArrayList<>();
    }
    public PlantingConditions plantingConditions;
    public PlantingProposal planting;
    public static class PlantingConditions {
        public String region, season, soil, irrigation, previousCrop, goal;
        public java.math.BigDecimal area;
    }
    public static class PlantingProposal {
        public int revision = 1;
        public List<CropCandidate> candidates = new ArrayList<>();
        public List<String> missingInfo = new ArrayList<>();
        public Long selectedCropId;
        public long savedAt;
        public String note;
    }
    public static class CropCandidate {
        public Long cropId;
        public String cropName, reason;
        public List<String> conditions = new ArrayList<>(), risks = new ArrayList<>(), evidenceIds = new ArrayList<>();
    }
    public static class Step {
        public String name, label, status = "running", summary;
        public long startedAt = System.currentTimeMillis(), finishedAt;
    }
    public static class Evidence {
        public String id, kind, title, source, url, text, scope;
        public String documentId, page, retrievalStatus;
        public Double retrievalScore;
        public long collectedAt = System.currentTimeMillis();
    }
    public static class Plan {
        public String title, serviceType = "田间巡查", remark;
        public int revision = 1;
        public List<String> hypotheses = new ArrayList<>(), missingInfo = new ArrayList<>(), actions = new ArrayList<>(), evidenceIds = new ArrayList<>();
    }
}
