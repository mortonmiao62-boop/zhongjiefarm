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
    public String contextFingerprint, contextNotice;
    public boolean contextChanged;
    public int modelCalls, toolCalls;
    public long inputTokens, outputTokens;
    public boolean usageAvailable;
    public List<Step> steps = new ArrayList<>();
    public List<Evidence> evidence = new ArrayList<>();
    public Plan plan;
    public long careSavedAt;
    public String careNote;
    public long reviewReminderAt;
    public List<ActionRecord> actionRecords = new ArrayList<>();
    public static class ActionRecord {
        public String submissionId, action, result, note;
        public int actionIndex;
        public long observedAt, submittedAt;
    }
    public ServiceOrder order;
    public String mode = "diagnosis";
    public String requestFingerprint;
    public InspectionFeedback feedback;
    public ReviewAssessment review;
    public AdviceBasis adviceBasis;
    public PhotoQuality photoQuality;
    public Boolean photosComparable;
    public String photoComparisonNote;
    public static class PhotoQuality {
        public String status, observation;
        public List<String> retake = new ArrayList<>();
    }
    public static class AdviceBasis {
        public List<BasisItem> items = new ArrayList<>();
        public List<String> missingConditions = new ArrayList<>();
    }
    public static class BasisItem {
        public String suggestion, applicability, reason, conflict, verify;
        public List<String> evidenceIds = new ArrayList<>();
    }
    public static class ObservationInput {
        public long observedAt;
        public String symptomPart, rootZone, pestSigns, trend, notes;
        public List<CheckInput> checks = new ArrayList<>();
    }
    public static class CheckInput { public int index; public String result, note; }
    public static class PhotoInput { public String base64, angle; public long capturedAt; }
    public static class InspectionFeedback {
        public long observedAt, submittedAt;
        public String symptomPart, rootZone, pestSigns, trend, notes;
        public List<InspectionCheck> checks = new ArrayList<>();
        public List<InspectionPhoto> photos = new ArrayList<>();
        public List<String> priorHypotheses = new ArrayList<>();
    }
    public static class InspectionCheck { public String action, result, note; }
    public static class InspectionPhoto { public String id, angle; public long capturedAt, receivedAt; public PhotoQuality quality; }
    public static class ReviewAssessment {
        public List<ActionReview> actionReviews = new ArrayList<>();
        public List<String> changes = new ArrayList<>();
        public String whenToReview;
        public List<String> facts = new ArrayList<>(), missingInfo = new ArrayList<>(), nextActions = new ArrayList<>(), escalation = new ArrayList<>();
        public List<HypothesisAssessment> hypotheses = new ArrayList<>();
        public List<String> evidenceIds = new ArrayList<>();
    }
    public static class ActionReview {
        public String previousAction, observation, decision, nextAction, reason;
        public List<String> evidenceIds=new ArrayList<>();
    }
    public static class HypothesisAssessment { public String hypothesis, status, reason; public List<String> evidenceIds = new ArrayList<>(); }
    public List<Retrieval> retrievals = new ArrayList<>();
    public List<FollowUp> followUps = new ArrayList<>();
    public Map<String,String> answers = new LinkedHashMap<>();
    public List<String> changes = new ArrayList<>();
    public static class Retrieval {
        public String outcome;
        public boolean fallback;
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
        public long startedAt;
        public String note;
    }
    public static class CropCandidate {
        public Long cropId;
        public String cropName, reason;
        public List<String> conditions = new ArrayList<>(), risks = new ArrayList<>(), evidenceIds = new ArrayList<>();
    }
    public static class Step {
        public String name, label, status = "running", summary;
        public String purpose;
        public List<String> evidenceIds = new ArrayList<>();
        public long startedAt = System.currentTimeMillis(), finishedAt;
    }
    public static class Evidence {
        public String publishedAt, reviewedAt;
        public List<String> applicabilityNotes = new ArrayList<>();
        public String id, kind, title, source, url, text, scope;
        public String documentId, page, retrievalStatus;
        public String crop;
        public Double retrievalScore;
        public long collectedAt = System.currentTimeMillis();
    }
    public static class Plan {
        public String purpose = "observation";
        public List<String> prerequisites = new ArrayList<>();
        public String title, serviceType = "田间巡查", remark;
        public String whenToReview, seekHelpIf;
        public int revision = 1;
        public List<String> hypotheses = new ArrayList<>(), missingInfo = new ArrayList<>(), actions = new ArrayList<>(), evidenceIds = new ArrayList<>();
        public List<String> facts = new ArrayList<>();
    }
}
