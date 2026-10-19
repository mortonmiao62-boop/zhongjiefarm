package com.zhongjie.farm.agent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jdbc.*;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AgentStoreWiringTest {
    @Test void bootProvidesJdbcAndSharedTransactionTemplate() {
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class, DataSourceTransactionManagerAutoConfiguration.class, TransactionAutoConfiguration.class))
            .withUserConfiguration(AgentRunStore.class)
            .withPropertyValues("spring.datasource.url=jdbc:h2:mem:wiring;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=")
            .run(ctx -> {
                assertNull(ctx.getStartupFailure());AgentRunStore s=ctx.getBean(AgentRunStore.class);
                AgentRun r=new AgentRun();r.id=UUID.randomUUID().toString();r.farmerId=7L;s.insert(r);
                assertEquals(r.id,s.get(r.id,7L).id);
            });
    }
}
