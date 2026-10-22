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

/** Opt-in real Qwen call with synthetic farm data and isolated H2. Never creates a business order. */
@EnabledIfEnvironmentVariable(named="AGENT_LIVE_SMOKE", matches="true")
class AgentLiveSmokeTest {
    @Test @SuppressWarnings("unchecked") void realModelCanUseToolsAndDraftWithoutExecuting() throws Exception {
        Map<String,Object> config;
        try (InputStream in=Files.newInputStream(Paths.get("src/main/resources/application.yml"))) { config=new Yaml().load(in); }
        Map<String,Object> ai=(Map<String,Object>)config.get("ai");
        Map<String,Object> dash=(Map<String,Object>)ai.get("dashscope");
        String key=new StandardEnvironment().resolvePlaceholders(String.valueOf(dash.get("api-key")));
        assertTrue(key != null && !key.isEmpty() && !key.startsWith("YOUR") && !key.contains("${"), "Configure DashScope before running live smoke");
        DashScopeClient real=new DashScopeClient();
        // Do not use ReflectionTestUtils for the credential: its DEBUG log prints values.
        Field field=DashScopeClient.class.getDeclaredField("apiKey");field.setAccessible(true);field.set(real,key);
        StandardEnvironment env = new StandardEnvironment();
        Map<String,Object> properties = new HashMap<>();
        for (Map.Entry<String,Object> section : ai.entrySet()) {
            if (section.getValue() instanceof Map)
                ((Map<String,Object>) section.getValue()).forEach((k,v) -> properties.put("ai."+section.getKey()+"."+k,v));
        }
        env.getPropertySources().addLast(new org.springframework.core.env.MapPropertySource("test-config",properties));
        String[][] bindings = {{"chatEndpoint","ai.chat.endpoint"},{"chatApiKey","ai.chat.api-key"},{"agentModel","ai.chat.model"},
            {"visionEndpoint","ai.vision.endpoint"},{"visionApiKey","ai.vision.api-key"}};
        for(String[] binding : bindings) {
            Field f=DashScopeClient.class.getDeclaredField(binding[0]);f.setAccessible(true);f.set(real,env.getProperty(binding[1]));
        }
        for(String name:Arrays.asList("chatModel","visionModel")) {
            Field f=DashScopeClient.class.getDeclaredField(name);f.setAccessible(true);
            f.set(real,String.valueOf(dash.getOrDefault(name.equals("chatModel")?"chat-model":"vision-model",name.equals("chatModel")?"qwen-plus":"qwen-vl-plus")));
        }
        TomatoAgentServiceTest fixture=new TomatoAgentServiceTest();fixture.setup();
        try {
            fixture.set(fixture.agent,"model",real);
            TomatoAgentService.Request request=fixture.request();
            request.question="这是软件测试的虚拟番茄地块，不是真实农业诊断。下部叶片发黄，没有土壤水分数据，请先查询环境和近期工单，检索黄叶资料，并起草仅含观察记录的人工巡查方案，不执行任何操作。";
            AgentRun run=fixture.agent.start(7L,request);
            long until=System.currentTimeMillis()+210000;
            do { Thread.sleep(250); run=fixture.agent.get(run.id,7L); } while(Arrays.asList("queued","running").contains(run.status) && System.currentTimeMillis()<until);
            assertEquals("awaiting_confirmation",run.status, "Live task failed: "+run.error);
            assertNotNull(run.plan);assertFalse(run.plan.evidenceIds.isEmpty());assertTrue(run.toolCalls>=4);
            verifyNoInteractions(fixture.orderMapper);
            assertEquals(0,fixture.jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class));
            System.out.println("LIVE_SMOKE_OK status="+run.status+" modelCalls="+run.modelCalls+" toolCalls="+run.toolCalls+" evidence="+run.evidence.size());
        } finally { fixture.cleanup(); }
    }
}
