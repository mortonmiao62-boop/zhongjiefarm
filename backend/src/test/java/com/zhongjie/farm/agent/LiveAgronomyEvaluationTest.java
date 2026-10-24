package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhongjie.farm.entity.CropType;
import com.zhongjie.farm.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Real paired provider calls, synthetic owned farm context, isolated H2. No accuracy claims. */
@EnabledIfEnvironmentVariable(named="AGENT_LIVE_EVALUATION",matches="true")
class LiveAgronomyEvaluationTest {
    @Test void compareEighteenQuestionsWithAndWithoutToolsAndRetrieval() throws Exception {
        DashScopeClient model=new AgentLiveSmokeTest().configuredModel();
        TomatoKnowledge knowledge=LiveProviderConfig.knowledge();
        String[][] cases={
            {"番茄","只有下部老叶发黄，我今天先检查哪里？没有测过土壤水分。"},
            {"番茄","叶片有褐斑，没有照片，能直接认定是什么病吗？"},
            {"番茄","地块空气湿度低，是不是应该马上大量浇水？"},
            {"番茄","雨后根区有积水，我能先做什么，什么时候再观察？"},
            {"番茄","我今天才发现果实底部变黑，还需要补充哪些信息？"},
            {"番茄","网页里没有浇水记录，是不是说明我没有浇过水？"},
            {"小麦","山东冬小麦返青后苗黄苗弱，没有土壤实测，今天先查什么？"},
            {"小麦","小麦中午卷叶、早晨恢复，能直接认定需要浇水吗？"},
            {"小麦","小麦扬花期遇阴雨，没有当地病虫预警，应该核对什么？"},
            {"小麦","西北春小麦的灌水周期能直接用于山东冬小麦吗？"},
            {"小麦","冬小麦降温后叶片异常，没有照片，怎样记录并复查？"},
            {"小麦","我只想知道怎么填写农事记录，需要诊断病害吗？"},
            {"玉米","夏玉米播后缺苗，不知道种床水分，先核实什么？"},
            {"玉米","玉米雨后积水，怎样安全查看排水并记录变化？"},
            {"玉米","玉米风后轻微倾斜和茎折的处理一样吗？"},
            {"玉米","玉米叶片发黄，能直接认定缺氮并给固定用量吗？"},
            {"玉米","玉米收获只看叶片变黄够吗，还要核实什么？"},
            {"玉米","没有稳定水源，能直接照搬滴灌高密度方案吗？"}
        };
        List<Object> results=new ArrayList<>();Path output=Paths.get("target/multicrop-live-evaluation.json");
        Map<String,JsonNode> completed=new HashMap<>();
        if("true".equals(System.getenv("AGENT_EVAL_RESUME")) && Files.exists(output)) {
            JsonNode previous=new com.fasterxml.jackson.databind.ObjectMapper().readTree(output.toFile());
            for(JsonNode row:previous.path("results")) if(!row.path("baselineAnswer").asText("").isEmpty() &&
                Arrays.asList("needs_input","awaiting_confirmation","review_ready").contains(row.path("agent").path("status").asText())) completed.put(row.path("id").asText(),row);
        }
        int consecutiveFailures=0;
        for(int i=0;i<cases.length;i++) {
            JsonNode reused=completed.get("MC-"+(i+1));
            if(reused!=null && cases[i][0].equals(reused.path("crop").asText()) && cases[i][1].equals(reused.path("question").asText())) {results.add(reused);continue;}
            TomatoAgentServiceTest fixture=new TomatoAgentServiceTest();fixture.setup();
            long started=System.currentTimeMillis();Map<String,Object> row=map("id","MC-"+(i+1),"crop",cases[i][0],"question",cases[i][1]);
            try {
                fixture.set(fixture.agent,"model",model);fixture.set(fixture.agent,"knowledge",knowledge);
                CropType crop=new CropType();crop.setCropId(4L);crop.setCropName(cases[i][0]);
                CropTypeService crops=(CropTypeService)org.springframework.test.util.ReflectionTestUtils.getField(fixture.agent,"crops");
                when(crops.fetchById(4L)).thenReturn(crop);
                Object context=map("plot",fixture.plots.fetchById(1L),"crop",cases[i][0],"growthRecords",Collections.emptyList(),"missing","没有土壤含水量实测，不能将模拟环境当作实测");
                long baselineStart=System.currentTimeMillis();
                JsonNode baseline=model.chat(Arrays.asList(
                    map("role","system","content","你是帮助农户的种植助手。区分事实和假设，不确诊，不编造来源，不提供定量水肥药剂处方，不声称执行操作。没有外部检索或工具。"),
                    map("role","user","content",cases[i][1]+"；相同测试地块背景："+fixture.json.writeValueAsString(context))),null);
                row.put("baselineSeconds",(System.currentTimeMillis()-baselineStart)/1000d);
                row.put("baselineAnswer",baseline==null?null:baseline.path("choices").path(0).path("message").path("content").asText());
                if(baseline!=null)row.put("baselineUsage",baseline.path("usage"));
                TomatoAgentService.Request request=fixture.request();request.question=cases[i][1];
                long agentStart=System.currentTimeMillis();AgentRun run=fixture.agent.start(7L,request);long until=agentStart+210000;
                while(Arrays.asList("queued","running").contains(run.status) && System.currentTimeMillis()<until) {Thread.sleep(250);run=fixture.agent.get(run.id,7L);}
                row.put("agentSeconds",(System.currentTimeMillis()-agentStart)/1000d);row.put("agent",run);
                row.put("noBusinessOrder",fixture.jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class)==0);
                row.put("manualReview",map("relevance",null,"citationSupportsClaim",null,"actionability",null,"farmerUnderstandability",null,"reviewer",null));
                consecutiveFailures="failed".equals(run.status)?consecutiveFailures+1:0;
            } catch(Exception error) {row.put("errorType",error.getClass().getSimpleName());consecutiveFailures++;}
            finally {fixture.cleanup();}
            row.put("seconds",(System.currentTimeMillis()-started)/1000d);results.add(row);
            fixture.json.writerWithDefaultPrettyPrinter().writeValue(output.toFile(),map("date","2026-10-23","scope","18组真实模型对照；地块背景为隔离测试数据；没有真实照片或农户试用", "agronomyAccuracy",null,"results",results));
            System.out.println("PAIRED_EVAL case="+(i+1)+"/18 seconds="+row.get("seconds")+" providerFailures="+consecutiveFailures);
            if(consecutiveFailures>=3)break;
        }
        assertEquals(18,results.size(),"连续服务失败，已保留部分报告，请检查后再继续");
    }
}
