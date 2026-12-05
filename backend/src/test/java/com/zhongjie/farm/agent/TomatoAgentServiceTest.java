package com.zhongjie.farm.agent;
import com.fasterxml.jackson.databind.JsonNode;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.*;
import com.zhongjie.farm.mapper.ServiceOrderMapper;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real journal/row locks/transactions in isolated H2 MySQL mode; model and farm APIs are fixtures. */
class TomatoAgentServiceTest {
    @Test void reminderLookupIncludesOlderTasksAndExcludesOtherAccountsAndClearedReminders(){
        AgentRun due=draft();due.reviewReminderAt=System.currentTimeMillis()-1000;due.createdAt=1;store.save(due);
        for(int i=0;i<25;i++){AgentRun other=draft();other.createdAt=System.currentTimeMillis()+i;store.save(other);}
        AgentRun foreign=new AgentRun();foreign.id=UUID.randomUUID().toString();foreign.reviewReminderAt=due.reviewReminderAt;foreign.farmerId=8L;store.insert(foreign);
        List<AgentRun> reminders=store.reminderCandidates(7L);
        assertEquals(1,reminders.size());assertEquals(due.id,reminders.get(0).id);
        due.reviewReminderAt=0;store.save(due);assertTrue(store.reminderCandidates(7L).isEmpty());
    }
    @Test void farmerCanSaveChecklistWithoutCreatingOrderAndRetryIsIdempotent() {
        AgentRun run = draft();
        AgentRun saved = agent.saveCare(run.id, 7L, confirmation());
        assertEquals("care_saved", saved.status);
        assertTrue(saved.careSavedAt > 0);
        assertEquals(saved.careSavedAt, agent.saveCare(run.id, 7L, confirmation()).careSavedAt);
        assertNull(saved.order);
        verifyNoInteractions(orders, orderMapper);
    }
    @Test void checklistRejectsOtherOwnerAndStaleRevision() {
        AgentRun run = draft();
        assertThrows(BizException.class, () -> agent.saveCare(run.id, 8L, confirmation()));
        TomatoAgentService.Confirmation changed = confirmation(); changed.revision = 9;
        assertThrows(BizException.class, () -> agent.saveCare(run.id, 7L, changed));
        verifyNoInteractions(orders, orderMapper);
    }
    TomatoAgentService agent;
    AgentRunStore store;
    JdbcTemplate jdbc;
    DashScopeClient model;
    LandPlotService plots;
    SimWeatherService weather;
    ServiceOrderService orders;
    ServiceOrderMapper orderMapper;
    ObjectMapper json = new ObjectMapper();
    @BeforeEach void setup() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE test_orders (id BIGINT AUTO_INCREMENT PRIMARY KEY, farmer_id BIGINT, plot_id BIGINT, remark VARCHAR(200))");
        store = new AgentRunStore(); set(store,"jdbc",jdbc); set(store,"transactions",new TransactionTemplate(new DataSourceTransactionManager(ds)));
        agent = new TomatoAgentService(); set(agent,"store",store);
        set(agent,"fieldConditions",new FieldConditions());
        TomatoKnowledge knowledge = new TomatoKnowledge(); knowledge.load(); set(agent,"knowledge",knowledge);
        model=mock(DashScopeClient.class); set(agent,"model",model);
        plots=mock(LandPlotService.class); set(agent,"plots",plots);
        LandPlot plot=new LandPlot(); plot.setPlotId(1L);plot.setFarmerId(7L);plot.setCropId(4L);plot.setPlotCode("番茄试验田");
        when(plots.fetchById(1L)).thenReturn(plot);
        CropTypeService crops=mock(CropTypeService.class); set(agent,"crops",crops);
        CropType crop=new CropType();crop.setCropId(4L);crop.setCropName("番茄");when(crops.fetchById(4L)).thenReturn(crop);
        GrowthRecordService growth=mock(GrowthRecordService.class);when(growth.byPlot(1L)).thenReturn(Collections.emptyList());set(agent,"growth",growth);
        weather=mock(SimWeatherService.class);when(weather.fetchByPlotId(1L,200)).thenReturn(Collections.emptyList());set(agent,"weather",weather);
        orders=mock(ServiceOrderService.class);set(agent,"orders",orders);
        orderMapper=mock(ServiceOrderMapper.class);set(agent,"orderMapper",orderMapper);
        when(orders.submit(eq(7L),eq(1L),eq("人工协助"),anyString())).thenAnswer(inv -> {
            jdbc.update("INSERT INTO test_orders(farmer_id,plot_id,remark) VALUES(7,1,?)",(String)inv.getArgument(3));
            return jdbc.queryForObject("SELECT MAX(id) FROM test_orders",Long.class);
        });
        when(orderMapper.selectById(anyLong())).thenAnswer(inv -> jdbc.query("SELECT * FROM test_orders WHERE id=?", (rs,n)-> {
            ServiceOrder o=new ServiceOrder();o.setOrderId(rs.getLong("id"));o.setFarmerId(rs.getLong("farmer_id"));o.setPlotId(rs.getLong("plot_id"));o.setRemark(rs.getString("remark"));o.setOrderStatus(0);o.setServiceType("人工协助");return o;
        },(Long)inv.getArgument(0)).stream().findFirst().orElse(null));
    }
    @AfterEach void cleanup() { agent.stop(); jdbc.execute("SET DB_CLOSE_DELAY 0"); }
    void set(Object target,String field,Object value) { ReflectionTestUtils.setField(target,field,value); }
    AgentRun draft() {
        AgentRun r=new AgentRun();r.id=UUID.randomUUID().toString();r.farmerId=7L;r.plotId=1L;r.cropId=4L;r.status="awaiting_confirmation";
        r.createdAt=r.updatedAt=System.currentTimeMillis();r.plan=new AgentRun.Plan();r.plan.remark="查看叶背和根区水分";r.contextFingerprint=AdviceContext.fingerprint(plots.fetchById(1L),Collections.emptyList());store.insert(r);return r;
    }
    TomatoAgentService.Confirmation confirmation() { TomatoAgentService.Confirmation c=new TomatoAgentService.Confirmation();c.revision=1;c.remark="核实黄叶部位，记录土壤湿润情况";return c; }
    TomatoAgentService.Request request() { TomatoAgentService.Request r=new TomatoAgentService.Request();r.plotId=1L;r.question="番茄黄叶，请安排巡查";return r; }
    AgentRun await(String id) throws Exception {
        long deadline=System.currentTimeMillis()+5000;
        while(System.currentTimeMillis()<deadline) {
            AgentRun r=agent.get(id,7L);
            if(!Arrays.asList("queued","running").contains(r.status)) return r;
            Thread.sleep(15);
        }
        throw new AssertionError("Task did not finish");
    }
    String response(String text) throws Exception { return json.writeValueAsString(TomatoAgentService.map("choices",Collections.singletonList(TomatoAgentService.map("message",TomatoAgentService.map("role","assistant","content",text))))); }
    String tool(String name, String args) throws Exception {
        return json.writeValueAsString(TomatoAgentService.map("choices",Collections.singletonList(TomatoAgentService.map("message",TomatoAgentService.map("role","assistant","tool_calls",Collections.singletonList(TomatoAgentService.map("id","tool-1","type","function","function",TomatoAgentService.map("name",name,"arguments",args))))))));
    }
    @Test void duplicateAndConcurrentConfirmCreateOneOrder() throws Exception {
        AgentRun r=draft();ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            Future<AgentRun> one=pool.submit(()->agent.confirm(r.id,7L,confirmation()));
            Future<AgentRun> two=pool.submit(()->agent.confirm(r.id,7L,confirmation()));
            assertEquals(one.get().order.getOrderId(),two.get().order.getOrderId());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class));
            assertEquals("completed",store.get(r.id,7L).status);
        } finally { pool.shutdownNow(); }
    }
    @Test void failedReadBackRollsBackBothOrderAndJournal() {
        AgentRun r=draft();doReturn(null).when(orderMapper).selectById(anyLong());
        assertThrows(IllegalStateException.class,()->agent.confirm(r.id,7L,confirmation()));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM test_orders",Integer.class));
        assertEquals("awaiting_confirmation",store.get(r.id,7L).status);
    }
    @Test void otherFarmerCannotReadOrConfirm() {
        AgentRun r=draft();assertThrows(BizException.class,()->agent.get(r.id,8L));assertThrows(BizException.class,()->agent.confirm(r.id,8L,confirmation()));verifyNoInteractions(orders);
    }
    @Test void foreignPlotCannotStart() { assertThrows(BizException.class,()->agent.start(8L,request()));verifyNoInteractions(model); }
    @Test void changedCropCannotConfirm() { AgentRun r=draft();plots.fetchById(1L).setCropId(9L);assertThrows(BizException.class,()->agent.confirm(r.id,7L,confirmation()));verifyNoInteractions(orders); }
    @Test void expiredDraftCannotConfirm() { AgentRun r=draft();r.createdAt-=86400001L;store.save(r);assertThrows(BizException.class,()->agent.confirm(r.id,7L,confirmation())); }
    @Test void wrongRevisionCannotConfirm() { AgentRun r=draft();TomatoAgentService.Confirmation c=confirmation();c.revision=2;assertThrows(BizException.class,()->agent.confirm(r.id,7L,c)); }
    @Test void rejectOverlongRemarkBeforeSqlWrite() { AgentRun r=draft();TomatoAgentService.Confirmation c=confirmation();c.remark=String.join("",Collections.nCopies(201,"字"));assertThrows(BizException.class,()->agent.confirm(r.id,7L,c));verifyNoInteractions(orders); }
    @Test void cancelledDraftCannotExecute() { AgentRun r=draft();assertEquals("cancelled",agent.cancel(r.id,7L).status);assertThrows(BizException.class,()->agent.confirm(r.id,7L,confirmation())); }
    @Test void interruptedRunIsRecoverableFailure() { AgentRun r=draft();r.status="running";store.save(r);assertEquals("failed",agent.get(r.id,7L).status);verifyNoInteractions(orders); }
    @Test void modelUnavailablePreservesEvidence() throws Exception {
        when(model.chat(anyList(),anyList())).thenReturn(null);
        AgentRun r=await(agent.start(7L,request()).id);assertEquals("failed",r.status);assertTrue(r.evidence.stream().anyMatch(e->"FIELD".equals(e.id)));assertTrue(r.retrievals.isEmpty());verifyNoInteractions(orders);
    }
    @Test void malformedModelResponseFailsWithoutNullPointer() throws Exception {
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree("{\"choices\":[]}"));
        AgentRun r=await(agent.start(7L,request()).id);assertEquals("failed",r.status);assertTrue(r.error.contains("有效响应"));
    }
    @Test void writeToolIsRejectedAndNeverInvokesOrderService() throws Exception {
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(tool("create_service_order","{}")),json.readTree(response("请确认巡查需求")));
        AgentRun r=await(agent.start(7L,request()).id);assertTrue(r.steps.stream().anyMatch(s->s.status.equals("error")));verifyNoInteractions(orders);
    }
    @Test void planWithFabricatedEvidenceIsRejected() throws Exception {
        String args="{\"title\":\"巡查\",\"remark\":\"检查叶片\",\"hypotheses\":[],\"missingInfo\":[],\"actions\":[\"拍照\"],\"evidenceIds\":[\"FAKE\"]}";
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(tool("draft_inspection_plan",args)),json.readTree(response("需要更多证据")));
        AgentRun r=await(agent.start(7L,request()).id);assertNull(r.plan);assertTrue(r.degraded);verifyNoInteractions(orders);
    }
    @Test void validPlanWaitsForHumanAndDoesNotWrite() throws Exception {
        String args="{\"title\":\"黄叶现场巡查\",\"remark\":\"检查叶片和土壤\",\"hypotheses\":[\"需排查水分\"],\"missingInfo\":[\"土壤含水量\"],\"actions\":[\"拍摄叶背\"],\"evidenceIds\":[\"FIELD\",\"TOMATO-01\"]}";
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(tool("retrieve_agronomy_evidence","{\"query\":\"黄叶 发黄\"}")),json.readTree(tool("review_advice_basis","{\"items\":[{\"suggestion\":\"拍摄叶背\",\"applicability\":\"conditional\",\"reason\":\"只适合初步观察\",\"conflict\":\"未发现明确冲突\",\"verify\":\"核实生育期\",\"evidenceIds\":[\"TOMATO-01\"]}],\"missingConditions\":[\"生育期\"]}")),json.readTree(tool("draft_inspection_plan",args)),json.readTree(response("已起草巡查方案")));
        AgentRun r=await(agent.start(7L,request()).id);assertEquals("awaiting_confirmation",r.status);assertNotNull(r.plan);verifyNoInteractions(orders);
    }
    @Test void trendUsesActualTimeWindowAndMarksDataSource() throws Exception {
        SimWeather old=new SimWeather();old.setSimTime(new Date(System.currentTimeMillis()-90000000L));old.setTemperature(new BigDecimal("99"));
        SimWeather now=new SimWeather();now.setSimTime(new Date());now.setTemperature(new BigDecimal("23"));
        now.setDataSource("weather_api");now.setSourceInfo("{\"temperature\":\"weather_api\",\"timeVerified\":true}");
        SimWeather simulated=new SimWeather();simulated.setSimTime(new Date());simulated.setTemperature(new BigDecimal("50"));simulated.setDataSource("simulated");
        SimWeather legacy=new SimWeather();legacy.setSimTime(new Date());legacy.setTemperature(new BigDecimal("60"));
        when(weather.fetchByPlotId(1L,200)).thenReturn(Arrays.asList(old,now,simulated,legacy));
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(tool("analyze_environment_trend","{}")),json.readTree(response("环境是模拟数据")));
        AgentRun r=await(agent.start(7L,request()).id);
        String text=r.evidence.stream().filter(e->e.id.equals("ENV")).findFirst().get().text;
        assertEquals(3,json.readTree(text).path("sampleCount").asInt());assertEquals(23,json.readTree(text).path("temperatureMax").asInt());assertEquals(2,json.readTree(text).path("excludedTemperatureSamples").asInt());assertTrue(text.contains("非") || text.contains("模拟"));
    }
    @Test void savedFieldConditionsBecomeContextInsteadOfRepeatedMissingQuestions() throws Exception {
        GrowthRecord record=new GrowthRecord();record.setRecordId(1L);record.setCropId(4L);record.setStage(FieldConditions.RECORD_STAGE);record.setOperator("农户自报#7");
        record.setDescription("{\"cropId\":4,\"region\":\"山东泰安\",\"growingMethod\":\"露地\",\"growthStage\":\"开花期\",\"waterSource\":\"滴灌\"}");
        GrowthRecordService growth=mock(GrowthRecordService.class);when(growth.byPlot(1L)).thenReturn(Collections.singletonList(record));set(agent,"growth",growth);
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(response("请结合已有记录核实现场情况")));
        AgentRun run=await(agent.start(7L,request()).id);String field=run.evidence.stream().filter(e->"FIELD".equals(e.id)).findFirst().get().text;
        JsonNode context=json.readTree(field);assertEquals("开花期",context.path("fieldConditions").path("growthStage").asText());
        assertEquals(1,context.path("missing").size());assertTrue(context.path("missing").get(0).asText().contains("土壤含水量"));
    }
    @Test void rejectsForgedToolParametersAndInvalidImages() throws Exception {
        assertThrows(BizException.class,()->TomatoAgentService.fields(json.readTree("{\"farmerId\":8}")));
        assertThrows(BizException.class,()->TomatoAgentService.validateImage("https://example.com/a.jpg"));
        assertThrows(BizException.class,()->TomatoAgentService.validateImage("data:image/jpeg;base64,aGVsbG8="));
    }
    @Test void lexicalRetrievalHasNoFabricatedHit() throws Exception {
        TomatoKnowledge k=new TomatoKnowledge();k.load();assertTrue(k.search("玉米价格").isEmpty());assertTrue(k.search("下部叶片发黄").stream().anyMatch(e->e.id.equals("TOMATO-01")));
    }
    @Test void photoObservationParticipatesInSameRun() throws Exception {
        when(model.vision(anyString(),anyString())).thenReturn("{\"status\":\"usable\",\"observation\":\"下部叶片黄化，不能确诊\",\"retake\":[\"补拍叶背\"]}");
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(response("照片中存在黄化线索[PHOTO]，需要现场核实。")));
        TomatoAgentService.Request req=request();req.imageBase64="data:image/jpeg;base64,/9j/2Q==";
        AgentRun r=await(agent.start(7L,req).id);
        assertTrue(r.evidence.stream().anyMatch(e->e.id.equals("PHOTO")));
        assertFalse(json.writeValueAsString(r).contains("/9j/2Q=="));
        assertEquals("needs_input",r.status);verifyNoInteractions(orders);
    }
    @Test void unsuitablePhotoStopsBeforeSymptomAdvice() throws Exception {
        when(model.vision(anyString(),anyString())).thenReturn("{\"status\":\"blurred\",\"observation\":\"叶片边缘模糊\",\"retake\":[\"固定手机后对焦叶片\"]}");
        TomatoAgentService.Request req=request();req.imageBase64="data:image/jpeg;base64,/9j/2Q==";
        AgentRun r=await(agent.start(7L,req).id);
        assertEquals("needs_input",r.status);assertNull(r.plan);assertEquals("blurred",r.photoQuality.status);
        assertTrue(r.answer.contains("固定手机"));verify(model,never()).chat(anyList(),anyList());
    }
    @Test void finalAnswerCannotCiteUnretrievedEvidence() throws Exception {
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(response("根据[PHOTO]判定黄叶")));
        AgentRun r=await(agent.start(7L,request()).id);assertEquals("failed",r.status);assertEquals("",r.answer);
    }
    @Test void otherCropDoesNotReceiveTomatoEvidence() throws Exception {
        CropTypeService cropService=mock(CropTypeService.class);CropType crop=new CropType();crop.setCropName("玉米");when(cropService.fetchById(4L)).thenReturn(crop);set(agent,"crops",cropService);
        when(model.chat(anyList(),anyList())).thenReturn(json.readTree(tool("retrieve_agronomy_evidence","{\"query\":\"发黄 烧苗\"}")),json.readTree(response("需要核实种肥和积水情况")));
        TomatoAgentService.Request req=request(); req.question="黄叶，请安排巡查"; // 不点名作物，走正常检索
        AgentRun r=await(agent.start(7L,req).id);
        assertFalse(r.evidence.stream().anyMatch(e->e.id.startsWith("TOMATO-")));
        assertTrue(r.evidence.stream().anyMatch(e->e.id.startsWith("CORN-")));
    }

    @Test void cropMismatchTriggersFollowUpWithoutCallingModel() throws Exception {
        // 地块登记作物是玉米（cropId=4），问题却点名番茄：服务端应拦截追问，不调用模型、不套用其他作物建议
        CropTypeService cropService=mock(CropTypeService.class);CropType corn=new CropType();corn.setCropName("玉米");when(cropService.fetchById(4L)).thenReturn(corn);set(agent,"crops",cropService);
        TomatoAgentService.Request req=request(); req.question="番茄叶片发黄怎么办";
        AgentRun r=await(agent.start(7L,req).id);
        assertEquals("needs_input",r.status);
        assertTrue(r.answer.contains("番茄"));
        assertTrue(r.answer.contains("玉米"));
        assertFalse(r.followUps.isEmpty());
        assertEquals("crop_target",r.followUps.get(0).id);
        verifyNoInteractions(model);
    }

    @Test void fallowPlotWithSpecificCropTriggersFollowUp() throws Exception {
        // 休耕地块问具体作物：同样拦截追问
        LandPlot fallow=new LandPlot();fallow.setPlotId(1L);fallow.setFarmerId(7L);fallow.setCropId(4L);fallow.setPlotCode("LP-IDLE-002");fallow.setPlotStatus(0);
        when(plots.fetchById(1L)).thenReturn(fallow);
        CropTypeService cropService=mock(CropTypeService.class);CropType corn=new CropType();corn.setCropName("玉米");when(cropService.fetchById(4L)).thenReturn(corn);set(agent,"crops",cropService);
        TomatoAgentService.Request req=request(); req.question="番茄叶片发黄";
        AgentRun r=await(agent.start(7L,req).id);
        assertEquals("needs_input",r.status);
        assertTrue(r.answer.contains("休耕"));
        verifyNoInteractions(model);
    }
}
