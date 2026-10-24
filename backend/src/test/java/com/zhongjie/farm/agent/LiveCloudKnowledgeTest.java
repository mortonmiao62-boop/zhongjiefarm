package com.zhongjie.farm.agent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="AGENT_LIVE_KNOWLEDGE",matches="true")
class LiveCloudKnowledgeTest {
    @Test void uploadedGrainDocumentsAreActuallyRetrieved() throws Exception {
        TomatoKnowledge knowledge=LiveProviderConfig.knowledge();
        for(String crop:new String[]{"小麦","玉米"}) {
            TomatoKnowledge.SearchResult result=knowledge.lookupForCrop(crop+" 规划 播种 积水",crop);
            assertTrue(result.method.contains("百炼"),"云端检索未成功："+result.status);
            assertFalse(result.matches.isEmpty(),crop+"未召回适用片段，请检查应用关联与索引状态");
            assertTrue(result.matches.stream().allMatch(e->TomatoKnowledge.appliesTo(e,crop)));
            System.out.println("CLOUD_CROP_OK crop="+crop+" matches="+result.matches.size()+" ms="+result.elapsedMs);
        }
    }
}
