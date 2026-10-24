package com.zhongjie.farm.agent;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhotoQualityTest {
    @Test void freeTextCannotBypassStructuredQualityGate(){AgentRun.PhotoQuality q=PhotoQuality.parse("直接确诊为病害");assertEquals("unverified",q.status);assertFalse(q.retake.isEmpty());assertFalse(q.observation.contains("确诊为"));}
    @Test void nonCropIncludesRetakeInstruction(){AgentRun.PhotoQuality q=PhotoQuality.parse("{\"status\":\"non_crop\",\"observation\":\"看见室内桌面\",\"retake\":[]}");assertEquals("non_crop",q.status);assertFalse(q.retake.isEmpty());}
    @Test void usableMeansVisibleNotDiagnosed(){AgentRun.PhotoQuality q=PhotoQuality.parse("```json\n{\"status\":\"usable\",\"observation\":\"可见叶缘黄化，病因不明\",\"retake\":[\"补拍整株\"]}\n```");assertEquals("usable",q.status);assertTrue(q.observation.contains("病因不明"));}
}
