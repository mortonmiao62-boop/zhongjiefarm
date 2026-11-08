package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AgentHistoryDeletionTest {
    private AgentRunStore store;
    @BeforeEach void setup() {
        DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");
        store=new AgentRunStore();
        ReflectionTestUtils.setField(store,"jdbc",new JdbcTemplate(ds));
        ReflectionTestUtils.setField(store,"transactions",new TransactionTemplate(new DataSourceTransactionManager(ds)));
    }
    private AgentRun add(long owner,String parent,String status) {
        AgentRun r=new AgentRun();r.id=UUID.randomUUID().toString();r.farmerId=owner;r.previousRunId=parent;r.status=status;store.insert(r);return r;
    }
    @Test void deletesFollowupsAndRemindersWithoutRemovingOtherConversations() {
        AgentRun root=add(7,null,"completed");root.reviewReminderAt=System.currentTimeMillis()+60000;store.save(root);
        AgentRun child=add(7,root.id,"completed"),grandchild=add(7,child.id,"failed"),other=add(7,null,"completed"),foreign=add(8,null,"completed");
        List<String> deleted=store.deleteBranch(root.id,7L);
        assertEquals(new HashSet<>(Arrays.asList(root.id,child.id,grandchild.id)),new HashSet<>(deleted));
        assertThrows(BizException.class,()->store.get(root.id,7L));
        assertThrows(BizException.class,()->add(7,root.id,"completed"));
        assertEquals(other.id,store.recent(7L).get(0).id);
        assertEquals(foreign.id,store.get(foreign.id,8L).id);
        assertTrue(store.reminderCandidates(7L).isEmpty());
    }
    @Test void anotherAccountCannotDeleteHistory() {
        AgentRun root=add(7,null,"completed");
        assertThrows(BizException.class,()->store.deleteBranch(root.id,8L));
        assertEquals(root.id,store.get(root.id,7L).id);
    }
    @Test void runningFollowupPreventsPartialDeletion() {
        AgentRun root=add(7,null,"completed"),child=add(7,root.id,"running");
        assertThrows(BizException.class,()->store.deleteBranch(root.id,7L));
        assertEquals(root.id,store.get(root.id,7L).id);
        assertEquals(child.id,store.get(child.id,7L).id);
    }
}
