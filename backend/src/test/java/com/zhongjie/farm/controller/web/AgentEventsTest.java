package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.agent.*;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.FarmerUser;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AgentEventsTest {
    TomatoAgentController controller;
    TomatoAgentService agent;
    @BeforeEach void setup(){controller=new TomatoAgentController();agent=mock(TomatoAgentService.class);ReflectionTestUtils.setField(controller,"agent",agent);}
    @AfterEach void stop(){controller.stopEvents();}
    MockHttpSession session(){MockHttpSession s=new MockHttpSession();FarmerUser user=new FarmerUser();user.setFarmerId(7L);s.setAttribute("farmerUser",user);return s;}
    @Test void pushesOwnedSnapshotAndCompletesTerminalTask() throws Exception {
        AgentRun run=new AgentRun();run.id="a1234567-1234-1234-1234-123456789012";run.status="needs_input";run.answer="补充信息后继续";run.updatedAt=1;
        when(agent.get(run.id,7L)).thenReturn(run);
        MockMvc mvc=MockMvcBuilders.standaloneSetup(controller).build();
        MvcResult result=mvc.perform(get("/web/ai/runs/"+run.id+"/events").session(session())).andExpect(request().asyncStarted()).andReturn();
        result.getAsyncResult(3000);
        String body=mvc.perform(asyncDispatch(result)).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/event-stream")).andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("event:snapshot"));assertTrue(body.contains(run.id));verify(agent,atLeastOnce()).get(run.id,7L);
    }
    @Test void rejectsGuestsAndInaccessibleTasksBeforeSubscribing() {
        assertThrows(BizException.class,()->controller.events("any",new MockHttpSession()));
        when(agent.get("unknown",7L)).thenThrow(new BizException(404,"任务不存在"));
        assertThrows(BizException.class,()->controller.events("unknown",session()));
    }
}
