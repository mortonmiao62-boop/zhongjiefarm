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
    public static class Step {
        public String name, label, status = "running", summary;
        public long startedAt = System.currentTimeMillis(), finishedAt;
    }
    public static class Evidence {
        public String id, kind, title, source, url, text, scope;
        public long collectedAt = System.currentTimeMillis();
    }
    public static class Plan {
        public String title, serviceType = "田间巡查", remark;
        public int revision = 1;
        public List<String> hypotheses = new ArrayList<>(), missingInfo = new ArrayList<>(), actions = new ArrayList<>(), evidenceIds = new ArrayList<>();
    }
}
