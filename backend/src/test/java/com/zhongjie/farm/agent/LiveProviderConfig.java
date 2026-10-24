package com.zhongjie.farm.agent;

import org.springframework.core.env.*;
import org.yaml.snakeyaml.Yaml;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Field;

/** Test-only configuration access. Never log credentials through reflection helpers. */
final class LiveProviderConfig {
    @SuppressWarnings("unchecked") static StandardEnvironment environment() throws Exception {
        Map<String,Object> values=new LinkedHashMap<>();
        for(Path path:Arrays.asList(Paths.get("src/main/resources/application.yml"),Paths.get("application-private.yml"))) {
            if(!Files.exists(path))continue;
            try(InputStream in=Files.newInputStream(path)) {
                Map<String,Object> config=new Yaml().load(in);
                Map<String,Object> ai=(Map<String,Object>)config.get("ai");
                if(ai!=null) for(Map.Entry<String,Object> section:ai.entrySet()) if(section.getValue() instanceof Map)
                    ((Map<String,Object>)section.getValue()).forEach((key,value)->values.put("ai."+section.getKey()+"."+key,value));
            }
        }
        StandardEnvironment env=new StandardEnvironment();
        env.getPropertySources().addLast(new MapPropertySource("local-test-config",values));return env;
    }
    static void set(Object target,String field,Object value) throws Exception {
        Field f=target.getClass().getDeclaredField(field);f.setAccessible(true);f.set(target,value);
    }
    static TomatoKnowledge knowledge() throws Exception {
        StandardEnvironment env=environment();TomatoKnowledge knowledge=new TomatoKnowledge();knowledge.load();
        set(knowledge,"cloudEnabled",true);
        for(String[] binding:new String[][]{{"workspaceId","workspace-id"},{"agentId","agent-id"},{"knowledgeBaseId","knowledge-base-id"},{"apiKey","api-key"}})
            set(knowledge,binding[0],env.getProperty("ai.knowledge."+binding[1]));
        set(knowledge,"minScore",env.getProperty("ai.knowledge.min-score",Double.class,0d));return knowledge;
    }
}
