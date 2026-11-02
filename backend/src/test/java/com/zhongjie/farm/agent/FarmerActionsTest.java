package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.FarmerUser;
import com.zhongjie.farm.common.LoginInterceptor;
import com.zhongjie.farm.common.SqlExceptionHandler;
import com.zhongjie.farm.controller.web.TomatoAgentController;
import com.zhongjie.farm.service.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FarmerActionsTest {
    JdbcTemplate jdbc;AgentRunStore store;FarmerActions actions;LandPlot plot;AgentRun run;
    @BeforeEach void setup() {
        DriverManagerDataSource source=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");jdbc=new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE test_growth(description TEXT)");
        AgentRunStore raw=new AgentRunStore();ReflectionTestUtils.setField(raw,"jdbc",jdbc);ReflectionTestUtils.setField(raw,"transactions",new TransactionTemplate(new DataSourceTransactionManager(source)));store=spy(raw);
        actions=new FarmerActions();ReflectionTestUtils.setField(actions,"store",store);ReflectionTestUtils.setField(actions,"schema",mock(GrowthRecordSchema.class));
        LandPlotService plots=mock(LandPlotService.class);plot=new LandPlot();plot.setPlotId(1L);plot.setFarmerId(7L);plot.setCropId(4L);when(plots.fetchById(1L)).thenReturn(plot);ReflectionTestUtils.setField(actions,"plots",plots);
        GrowthRecordService growth=mock(GrowthRecordService.class);doAnswer(call->{jdbc.update("INSERT INTO test_growth VALUES(?)",(String)call.getArgument(3));return null;}).when(growth).addAt(anyLong(),anyLong(),anyString(),anyString(),isNull(),anyString(),any(Date.class));ReflectionTestUtils.setField(actions,"growth",growth);
        run=new AgentRun();run.id=UUID.randomUUID().toString();run.farmerId=7L;run.plotId=1L;run.cropId=4L;run.status="awaiting_confirmation";run.createdAt=run.updatedAt=System.currentTimeMillis();run.plan=new AgentRun.Plan();run.plan.actions.add("核实根区实际情况");store.insert(run);
    }
    @AfterEach void close(){jdbc.execute("SET DB_CLOSE_DELAY 0");}
    FarmerActions.Input input(){FarmerActions.Input in=new FarmerActions.Input();in.submissionId=UUID.randomUUID().toString();in.actionIndex=0;in.result="done";in.note="已查看根区，表面湿润，未测量含水量";in.observedAt=System.currentTimeMillis()-60000;return in;}
    @Test void retryIsIdempotentAndJournalLinksTheCanonicalStep() {
        FarmerActions.Input in=input();AgentRun saved=actions.record(run.id,7L,in);assertEquals(1,saved.actionRecords.size());
        actions.record(run.id,7L,in);assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM test_growth",Integer.class));
        String text=jdbc.queryForObject("SELECT description FROM test_growth",String.class);assertTrue(text.startsWith("[关联建议任务 "+run.id));assertTrue(text.contains("核实根区实际情况"));assertTrue(text.contains("自报已完成"));
        in.note="改变了内容";assertEquals(409,assertThrows(BizException.class,()->actions.record(run.id,7L,in)).getErrCode());
    }
    @Test void journalFailureRollsBackTheGrowthRecordAndAllowsSafeRetry() {
        FarmerActions.Input in=input();doThrow(new IllegalStateException("journal write failure")).when(store).save(any());
        assertThrows(IllegalStateException.class,()->actions.record(run.id,7L,in));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM test_growth",Integer.class));assertTrue(store.get(run.id,7L).actionRecords.isEmpty());
        doCallRealMethod().when(store).save(any());actions.record(run.id,7L,in);assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM test_growth",Integer.class));
    }
    @Test void ownershipCropAndActualTimeAreChecked() {
        FarmerActions.Input in=input();assertThrows(BizException.class,()->actions.record(run.id,8L,in));
        plot.setCropId(1L);assertThrows(BizException.class,()->actions.record(run.id,7L,in));plot.setCropId(4L);
        in.actionIndex=4;assertThrows(BizException.class,()->actions.record(run.id,7L,in));in.actionIndex=0;in.observedAt=System.currentTimeMillis()+86400000;assertThrows(BizException.class,()->actions.record(run.id,7L,in));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM test_growth",Integer.class));
    }
    @Test void reviewSubmissionClearsReminderAtomicallyAndFailedInsertLeavesItPending() {
        long due=System.currentTimeMillis()+3600000;actions.remind(run.id,7L,due);assertEquals(due,store.get(run.id,7L).reviewReminderAt);
        AgentRun next=new AgentRun();next.id=UUID.randomUUID().toString();next.farmerId=7L;next.mode="review";next.previousRunId=run.id;next.createdAt=next.updatedAt=System.currentTimeMillis();store.insertReview(next,run.id);assertEquals(0,store.get(run.id,7L).reviewReminderAt);
        actions.remind(run.id,7L,due);assertThrows(RuntimeException.class,()->store.insertReview(next,run.id));assertEquals(due,store.get(run.id,7L).reviewReminderAt);
        actions.remind(run.id,7L,0);assertEquals(0,store.get(run.id,7L).reviewReminderAt);assertThrows(BizException.class,()->actions.remind(run.id,7L,System.currentTimeMillis()-1));
    }
    @Test void endpointsRequireFarmerSessionAndIgnoreClientOwnership() throws Exception {
        TomatoAgentController controller=new TomatoAgentController();FarmerActions endpoint=mock(FarmerActions.class);ReflectionTestUtils.setField(controller,"farmerActions",endpoint);
        when(endpoint.record(eq(run.id),eq(7L),any())).thenReturn(run);
        MockMvc mvc=MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new SqlExceptionHandler()).addInterceptors(new LoginInterceptor()).build();
        mvc.perform(post("/web/ai/runs/"+run.id+"/actions").contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/web/ai/runs/"+run.id+"/reminder").sessionAttr("webAdmin",new Object()).contentType("application/json").content("{\"dueAt\":0}")).andExpect(status().isUnauthorized());verifyNoInteractions(endpoint);
        FarmerUser farmer=new FarmerUser();farmer.setFarmerId(7L);
        mvc.perform(post("/web/ai/runs/"+run.id+"/actions").sessionAttr("farmerUser",farmer).contentType("application/json").content("{\"farmerId\":999,\"actionIndex\":0}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.farmData.id").value(run.id));
        verify(endpoint).record(eq(run.id),eq(7L),any());
        mvc.perform(post("/web/ai/runs/"+run.id+"/reminder").sessionAttr("farmerUser",farmer).contentType("application/json").content("{}"))
            .andExpect(jsonPath("$.code").value(400));controller.stopEvents();
    }
}
