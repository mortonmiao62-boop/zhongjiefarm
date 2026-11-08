package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Real H2 journal and row-lock persistence; model outputs are explicit fixtures, not an agronomy evaluation. */
class PlantingAdvisorTest {
    @Test void wheatCandidateCanCiteWheatRetrieval() throws Exception {
        when(f.model.chat(anyList(), anyList())).thenReturn(
            f.json.readTree(f.tool("retrieve_planting_evidence", "{\"cropId\":5,\"query\":\"播种 规划 品种\"}")),
            f.json.readTree(f.tool("draft_planting_candidates", args(5L, Arrays.asList("CONDITIONS", "CATALOG", "WHEAT-01")))),
            f.json.readTree(f.response("按地区核对品种与播期[WHEAT-01]，这只是条件性比较。")));
        AgentRun result = done(request());
        assertEquals("planting_review", result.status, result.error);
        assertEquals("小麦", result.planting.candidates.get(0).cropName);
        assertTrue(result.evidence.stream().anyMatch(e -> "WHEAT-01".equals(e.id) && "小麦".equals(e.crop)));
    }
    @Test void wheatCandidateCannotBorrowCornRetrieval() throws Exception {
        AgentRun old = proposal(false);
        AgentRun.Evidence wrong = new AgentRun.Evidence(); wrong.id="CORN-01"; wrong.kind="knowledge"; wrong.crop="玉米";
        // Exercise the candidate validator with explicit foreign-crop evidence.
        java.lang.reflect.Method dispatch = PlantingAdvisor.class.getDeclaredMethod("dispatch",AgentRun.class,List.class,String.class,String.class);
        dispatch.setAccessible(true);
        AgentRun run = new AgentRun(); run.evidence.addAll(old.evidence); run.evidence.add(wrong);
        java.lang.reflect.InvocationTargetException error = assertThrows(java.lang.reflect.InvocationTargetException.class,
            () -> dispatch.invoke(advisor,run,crops.fetchAll(),"draft_planting_candidates",args(5L,Arrays.asList("CONDITIONS","CATALOG","CORN-01"))));
        assertTrue(error.getCause() instanceof BizException);
    }
    TomatoAgentServiceTest f;
    PlantingAdvisor advisor;
    CropTypeService crops;
    @BeforeEach void setup() throws Exception {
        f=new TomatoAgentServiceTest();f.setup();advisor=new PlantingAdvisor();
        crops=(CropTypeService)ReflectionTestUtils.getField(f.agent,"crops");
        CropType tomato=crops.fetchById(4L), wheat=new CropType();wheat.setCropId(5L);wheat.setCropName("小麦");
        when(crops.fetchAll()).thenReturn(Arrays.asList(tomato,wheat));when(crops.fetchById(5L)).thenReturn(wheat);
        ReflectionTestUtils.setField(advisor,"store",f.store);ReflectionTestUtils.setField(advisor,"crops",crops);
        ReflectionTestUtils.setField(advisor,"plots",f.plots);ReflectionTestUtils.setField(advisor,"model",f.model);
        TomatoKnowledge knowledge=new TomatoKnowledge();knowledge.load();ReflectionTestUtils.setField(advisor,"knowledge",knowledge);
        ReflectionTestUtils.setField(f.agent,"plantingAdvisor",advisor);
        f.plots.fetchById(1L).setPlotStatus(0);f.plots.fetchById(1L).setPlotArea(new BigDecimal("2.4"));
        ReflectionTestUtils.setField(advisor,"growth",ReflectionTestUtils.getField(f.agent,"growth"));
    }
    @AfterEach void cleanup(){f.cleanup();}
    @Test void realPlotRejectsPartialAreaBeforeModelIsCalled() {
        TomatoAgentService.Request request=request();request.plotId=1L;request.plantingConditions.area=BigDecimal.ONE;
        assertThrows(BizException.class,()->advisor.validate(1L,7L,request.plantingConditions));
        verifyNoInteractions(f.model);
        request.plantingConditions.area=new BigDecimal("2.4");
        assertDoesNotThrow(()->advisor.validate(1L,7L,request.plantingConditions));
    }
    TomatoAgentService.Request request(){
        TomatoAgentService.Request r=new TomatoAgentService.Request();r.mode="planting";r.question="比较番茄与小麦，说明适用条件";
        AgentRun.PlantingConditions c=new AgentRun.PlantingConditions();c.region="山东寿光";c.season="2027年春季，露地";c.soil="壤土，排水良好";c.irrigation="有稳定水源";c.previousCrop="小麦";c.goal="家庭采摘，低维护";c.area=new BigDecimal("2.4");r.plantingConditions=c;return r;
    }
    String args(Long cropId,List<String> refs) throws Exception {
        return f.json.writeValueAsString(map("candidates",Collections.singletonList(map("cropId",cropId,"reason","根据用户条件先做候选比较，需核实当地品种","conditions",Arrays.asList("核实播种季节","现场确认根区排水"),"risks",Collections.singletonList("目录不是本地品种适种试验"),"evidenceIds",refs)),"missingInfo",Collections.singletonList("品种尚待确认")));
    }
    void model(String args) throws Exception {when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("draft_planting_candidates",args)),f.json.readTree(f.response("根据[CONDITIONS]和[CATALOG]进行条件性比较，尚未保存或执行。")));}
    AgentRun done(TomatoAgentService.Request request) throws Exception {return f.await(f.agent.start(7L,request).id);}
    AgentRun proposal(boolean real) throws Exception {model(args(4L,Arrays.asList("CONDITIONS","CATALOG")));TomatoAgentService.Request r=request();if(real)r.plotId=1L;return done(r);}
    PlantingAdvisor.Confirmation confirmation(){PlantingAdvisor.Confirmation c=new PlantingAdvisor.Confirmation();c.revision=1;c.cropId=4L;c.note="播前再核实土壤与当地品种";return c;}
    @Test void virtualPlanningNeverBorrowsCurrentFieldOrWeather() throws Exception {
        clearInvocations(f.plots);AgentRun r=proposal(false);assertEquals("planting_review",r.status,r.error);assertNull(r.plotId);assertEquals("番茄",r.planting.candidates.get(0).cropName);
        verifyNoInteractions(f.plots,f.weather,f.orders,f.orderMapper);assertEquals(2,r.modelCalls);assertTrue(r.steps.stream().anyMatch(s->s.name.equals("draft_planting_candidates")));
        assertTrue(f.store.get(r.id,7L).evidence.stream().anyMatch(e->e.id.equals("CATALOG")));
    }
    @Test void changingConditionsCreatesRevisionWithoutMutatingSavedRun() throws Exception {
        AgentRun old=proposal(false);Thread.sleep(30);
        model(args(5L,Arrays.asList("CONDITIONS","CATALOG")));
        TomatoAgentService.Request request=request();request.previousRunId=old.id;request.plantingConditions.irrigation="水源仍需确认";
        AgentRun updated=done(request);
        assertEquals("planting_review",updated.status,updated.error);
        assertTrue(updated.changes.stream().anyMatch(c->c.contains("水源")));
        assertTrue(updated.changes.stream().anyMatch(c->c.contains("番茄 → 小麦")));
        assertEquals("番茄",f.store.get(old.id,7L).planting.candidates.get(0).cropName);
    }
    @Test void ownershipAndIdleStatusAreCheckedBeforeModel() {
        TomatoAgentService.Request r=request();r.plotId=1L;assertThrows(BizException.class,()->f.agent.start(8L,r));
        f.plots.fetchById(1L).setPlotStatus(1);assertThrows(BizException.class,()->f.agent.start(7L,r));verifyNoInteractions(f.model);
    }
    @Test void validatesAreaAndConditionsBeforeStartingTask() {
        TomatoAgentService.Request r=request();r.plantingConditions.area=BigDecimal.ZERO;assertThrows(BizException.class,()->f.agent.start(7L,r));
        r.plantingConditions.area=BigDecimal.ONE;r.plantingConditions.region="";assertThrows(BizException.class,()->f.agent.start(7L,r));verifyNoInteractions(f.model);
    }
    @Test void planningAreaCannotExceedRegisteredArea() {
        f.plots.fetchById(1L).setPlotArea(new BigDecimal("2"));TomatoAgentService.Request r=request();r.plotId=1L;
        assertThrows(BizException.class,()->f.agent.start(7L,r));verifyNoInteractions(f.model);
    }
    @Test void noCandidateIsInventedWhenModelOnlyAsksForInformation() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.response("请补充当地气候与品种")));AgentRun r=done(request());assertEquals("needs_input",r.status);assertNull(r.planting);
    }
    @Test void nonexistentCropCannotBecomePreviewCard() throws Exception {
        model(args(999L,Arrays.asList("CONDITIONS","CATALOG")));AgentRun r=done(request());assertNull(r.planting);assertTrue(r.degraded);
    }
    @Test void inventedReferencesAreRejected() throws Exception {
        model(args(4L,Arrays.asList("CONDITIONS","CATALOG","FAKE")));assertNull(done(request()).planting);
    }
    @Test void unrequestedTomatoReferenceIsRejected() throws Exception {
        model(args(4L,Arrays.asList("CONDITIONS","CATALOG","TOMATO-01")));assertNull(done(request()).planting);
    }
    @Test void nonTomatoCannotBorrowTomatoEvidence() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("retrieve_planting_evidence","{\"cropId\":4,\"query\":\"番茄黄叶\"}")),f.json.readTree(f.tool("draft_planting_candidates",args(5L,Arrays.asList("CONDITIONS","CATALOG","TOMATO-01")))),f.json.readTree(f.response("小麦还需要当地资料")));
        AgentRun r=done(request());assertTrue(r.evidence.stream().anyMatch(e->e.id.equals("TOMATO-01")));assertNull(r.planting);
    }
    @Test void onlyRealRetrievedTomatoEvidenceCanSupportCandidate() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("retrieve_planting_evidence","{\"cropId\":4,\"query\":\"番茄黄叶\"}")),f.json.readTree(f.tool("draft_planting_candidates",args(4L,Arrays.asList("CONDITIONS","CATALOG","TOMATO-01")))),f.json.readTree(f.response("需核实前茬与土壤。")));
        AgentRun r=done(request());assertNotNull(r.planting);assertTrue(r.evidence.stream().anyMatch(e->e.url!=null));
    }
    @Test void virtualConfirmationPersistsMemoWithoutPlantingOrOrder() throws Exception {
        AgentRun r=proposal(false);AgentRun saved=advisor.confirm(r.id,7L,confirmation());assertEquals("planting_saved",saved.status);assertEquals(Long.valueOf(4),saved.planting.selectedCropId);assertTrue(saved.planting.savedAt>0);
        assertEquals(saved.planting.note,f.store.get(r.id,7L).planting.note);verifyNoInteractions(f.orders,f.orderMapper);assertNull(saved.order);
    }
    @Test void sameConfirmationIsIdempotentIncludingConcurrentRequests() throws Exception {
        AgentRun r=proposal(false);ExecutorService pool=Executors.newFixedThreadPool(2);
        try{Future<AgentRun>a=pool.submit(()->advisor.confirm(r.id,7L,confirmation()));Future<AgentRun>b=pool.submit(()->advisor.confirm(r.id,7L,confirmation()));assertEquals(a.get().planting.savedAt,b.get().planting.savedAt);assertEquals(1,f.store.get(r.id,7L).steps.stream().filter(s->s.name.equals("save_planting_plan")).count());}finally{pool.shutdownNow();}
    }
    @Test void cannotSaveSomeoneElsesTaskOrUnexpectedCandidate() throws Exception {
        AgentRun r=proposal(false);assertThrows(BizException.class,()->advisor.confirm(r.id,8L,confirmation()));PlantingAdvisor.Confirmation c=confirmation();c.cropId=5L;assertThrows(BizException.class,()->advisor.confirm(r.id,7L,c));
    }
    @Test void cannotSaveStaleVersionOrExpiredProposal() throws Exception {
        AgentRun r=proposal(false);PlantingAdvisor.Confirmation c=confirmation();c.revision=2;assertThrows(BizException.class,()->advisor.confirm(r.id,7L,c));
        r.createdAt=System.currentTimeMillis()-86400001L;f.store.save(r);assertThrows(BizException.class,()->advisor.confirm(r.id,7L,confirmation()));
    }
    @Test void occupiedOrTransferredPlotCannotBeConfirmed() throws Exception {
        AgentRun r=proposal(true);f.plots.fetchById(1L).setPlotStatus(1);assertThrows(BizException.class,()->advisor.confirm(r.id,7L,confirmation()));
        f.plots.fetchById(1L).setPlotStatus(0);f.plots.fetchById(1L).setFarmerId(8L);assertThrows(BizException.class,()->advisor.confirm(r.id,7L,confirmation()));
    }
    @Test void changedCatalogCannotBeConfirmed() throws Exception {
        AgentRun r=proposal(false);crops.fetchById(4L).setCropName("已变更的品种");assertThrows(BizException.class,()->advisor.confirm(r.id,7L,confirmation()));
    }
    @Test void cancelledProposalCannotBeSaved() throws Exception {
        AgentRun r=proposal(false);assertEquals("cancelled",f.agent.cancel(r.id,7L).status);assertThrows(BizException.class,()->advisor.confirm(r.id,7L,confirmation()));
    }
    @Test void historyCannotMixVirtualAndRealField() throws Exception {
        AgentRun old=proposal(false);TomatoAgentService.Request r=request();r.plotId=1L;r.previousRunId=old.id;assertThrows(BizException.class,()->f.agent.start(7L,r));
    }
    @Test void modelFailureLeavesInputsAndCatalogRecoverable() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(null);AgentRun r=done(request());assertEquals("failed",r.status);assertNotNull(r.plantingConditions);assertNull(r.planting);assertEquals(2,r.evidence.size());
    }
    @Test void unsafeWriteToolDoesNotCreateOrders() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("plant_now","{}")),f.json.readTree(f.response("只能提供规划")));AgentRun r=done(request());assertNull(r.planting);assertTrue(r.degraded);verifyNoInteractions(f.orders,f.orderMapper);
    }
}
