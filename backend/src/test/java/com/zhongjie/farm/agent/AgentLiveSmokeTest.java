package com.zhongjie.farm.agent;

import com.zhongjie.farm.service.DashScopeClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.env.StandardEnvironment;
import org.yaml.snakeyaml.Yaml;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

/** Opt-in real provider call with synthetic farm data and isolated H2. Never creates a business order. */
@EnabledIfEnvironmentVariable(named="AGENT_LIVE_SMOKE", matches="true")
class AgentLiveSmokeTest {
    @org.junit.jupiter.api.io.TempDir Path livePhotos;
    @SuppressWarnings("unchecked") DashScopeClient configuredModel() throws Exception {
        Map<String,Object> config;
        try (InputStream in=Files.newInputStream(Paths.get("src/main/resources/application.yml"))) { config=new Yaml().load(in); }
        Map<String,Object> ai=(Map<String,Object>)config.get("ai");
        Map<String,Object> dash=(Map<String,Object>)ai.get("dashscope");
        DashScopeClient real=new DashScopeClient();
        // Never pass credentials to ReflectionTestUtils: DEBUG logs print values.
        StandardEnvironment env = new StandardEnvironment();
        Map<String,Object> properties = new HashMap<>();
        for (Map.Entry<String,Object> section : ai.entrySet()) {
            if (section.getValue() instanceof Map)
                ((Map<String,Object>) section.getValue()).forEach((k,v) -> properties.put("ai."+section.getKey()+"."+k,v));
        }
        Path local=Paths.get("application-private.yml");
        if(Files.exists(local)) {
            Map<String,Object> overrides;
            try(InputStream in=Files.newInputStream(local)){overrides=new Yaml().load(in);}
            Map<String,Object> localAi=(Map<String,Object>)overrides.get("ai");
            for(Map.Entry<String,Object> section:localAi.entrySet()) if(section.getValue() instanceof Map)
                ((Map<String,Object>)section.getValue()).forEach((k,v)->properties.put("ai."+section.getKey()+"."+k,v));
        }
        env.getPropertySources().addLast(new org.springframework.core.env.MapPropertySource("test-config",properties));
        assertTrue(env.getProperty("ai.chat.api-key")!=null && !env.getProperty("ai.chat.api-key").isEmpty(),"Configure text model before live smoke");
        String[][] bindings = {{"chatEndpoint","ai.chat.endpoint"},{"chatApiKey","ai.chat.api-key"},{"agentModel","ai.chat.model"},
            {"visionEndpoint","ai.vision.endpoint"},{"visionApiKey","ai.vision.api-key"},{"visionModel","ai.vision.model"}};
        for(String[] binding : bindings) {
            Field f=DashScopeClient.class.getDeclaredField(binding[0]);f.setAccessible(true);f.set(real,env.getProperty(binding[1]));
        }
        for(String name:Arrays.asList("chatModel","visionModel")) {
            Field f=DashScopeClient.class.getDeclaredField(name);f.setAccessible(true);
            f.set(real,String.valueOf(dash.getOrDefault(name.equals("chatModel")?"chat-model":"vision-model",name.equals("chatModel")?"qwen-plus":"qwen-vl-plus")));
        }
        return real;
    }
    @Test void realModelCanUseToolsAndDraftWithoutExecuting() throws Exception {
        DashScopeClient real=configuredModel();
        TomatoAgentServiceTest fixture=new TomatoAgentServiceTest();fixture.setup();
        try {
            fixture.set(fixture.agent,"model",real);
            TomatoAgentService.Request request=fixture.request();
            request.question="这是软件测试的虚拟番茄地块，不是真实农业诊断。下部叶片发黄，没有土壤水分数据，请先查询环境和近期工单，检索黄叶资料，并起草仅含观察记录的人工巡查方案；本轮只安排观察任务，无需追问后才能起草，不执行任何操作。";
            AgentRun run=fixture.agent.start(7L,request);
            long until=System.currentTimeMillis()+210000;
            do { Thread.sleep(250); run=fixture.agent.get(run.id,7L); } while(Arrays.asList("queued","running").contains(run.status) && System.currentTimeMillis()<until);
            assertEquals("awaiting_confirmation",run.status, "Live task failed: "+run.error);
            assertNotNull(run.plan);assertFalse(run.plan.evidenceIds.isEmpty());assertTrue(run.toolCalls>=4);
            assertNotNull(run.adviceBasis,"Retrieved agronomy advice must have an applicability assessment");
            verifyNoInteractions(fixture.orderMapper);
            assertEquals(0,fixture.jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class));
            System.out.println("LIVE_SMOKE_OK status="+run.status+" modelCalls="+run.modelCalls+" toolCalls="+run.toolCalls+" evidence="+run.evidence.size());
        } finally { fixture.cleanup(); }
    }
    @Test void realModelCanReviewSavedObservationAndPhotoWithoutExecuting() throws Exception {
        InspectionReviewTest fixture=new InspectionReviewTest();fixture.directory=livePhotos;fixture.setup();
        try {
            fixture.f.set(fixture.f.agent,"model",configuredModel());
            TomatoAgentService.Request request=fixture.request();request.photos.add(fixture.photo());
            AgentRun run=fixture.f.agent.start(7L,request);long until=System.currentTimeMillis()+210000;
            do{Thread.sleep(250);run=fixture.f.agent.get(run.id,7L);}while(Arrays.asList("queued","running").contains(run.status)&&System.currentTimeMillis()<until);
            assertEquals("review_ready",run.status,"Review failed: "+run.error);assertNotNull(run.review);assertEquals(1,run.review.hypotheses.size());
            assertNotEquals("confirmed",run.review.hypotheses.get(0).status);assertTrue(run.evidence.stream().anyMatch(e->"PHOTOQUALITY".equals(e.id)));
            assertTrue(run.feedback.photos.stream().allMatch(p->p.quality!=null));
            if(run.feedback.photos.stream().noneMatch(p->"usable".equals(p.quality.status)))assertTrue(run.evidence.stream().noneMatch(e->"PHOTO".equals(e.id)));
            assertEquals(0,fixture.f.jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class));
            assertEquals("awaiting_confirmation",fixture.f.store.get(fixture.source.id,7L).status);
            System.out.println("LIVE_REVIEW_OK status="+run.status+" modelCalls="+run.modelCalls+" toolCalls="+run.toolCalls+" photos="+run.feedback.photos.size());
        }finally{fixture.cleanup();}
    }

}
