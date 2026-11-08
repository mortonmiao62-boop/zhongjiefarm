package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.*;
import com.zhongjie.farm.agent.AgentRun;
import com.zhongjie.farm.agent.AgentRunStore;
import com.zhongjie.farm.agent.FieldConditions;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FarmerNotebookTest {
    @Test void correctionAppendsNoteWithoutRewritingOriginal() {
        GrowthRecord original=new GrowthRecord();original.setRecordId(11L);original.setCropId(4L);original.setOperator("农户自报#7");
        when(growth.byPlot(1L)).thenReturn(java.util.Collections.singletonList(original));
        FarmerNotebookController.RecordInput input=new FarmerNotebookController.RecordInput();input.description="实际为昨天傍晚浇水";
        controller.correct(1L,11L,input,session);
        verify(growth).add(eq(1L),eq(4L),eq("记录更正"),contains("更正记录 #11"),isNull(),eq("农户自报#7"));
        verify(growth,never()).modify(any(),any(),any(),any(),any(),any(),any());
    }
    @Test void cannotCorrectHistoricalOperatorOrForeignRecord() {
        GrowthRecord original=new GrowthRecord();original.setRecordId(11L);original.setOperator("管理员");when(growth.byPlot(1L)).thenReturn(java.util.Collections.singletonList(original));
        assertThrows(BizException.class,()->controller.correct(1L,11L,new FarmerNotebookController.RecordInput(),session));
        assertThrows(BizException.class,()->controller.correct(1L,99L,new FarmerNotebookController.RecordInput(),session));
        verify(growth,never()).add(any(),any(),any(),any(),any(),any());
    }
    @Test void cropChangeNeedsExplicitConfirmationAndCannotChangeOwner() {
        FarmerNotebookController.FieldInput input=new FarmerNotebookController.FieldInput();input.name="南边地";input.soil="壤土";input.area=BigDecimal.ONE;input.cropId=5L;
        assertThrows(BizException.class,()->controller.update(1L,input,session));
        input.confirmCropChange=true;controller.update(1L,input,session);
        verify(plots).modifyLandPlot(argThat(p->p.getFarmerId().equals(7L) && p.getCropId().equals(5L)));
    }
    FarmerNotebookController controller;
    LandPlotService plots;
    GrowthRecordService growth;
    AgentRunStore runs;
    FieldConditions conditions;
    MockHttpSession session;
    @BeforeEach void setup() {
        controller = new FarmerNotebookController(); plots = mock(LandPlotService.class); growth = mock(GrowthRecordService.class);
        ReflectionTestUtils.setField(controller, "plots", plots); ReflectionTestUtils.setField(controller, "growth", growth);
        runs=mock(AgentRunStore.class);ReflectionTestUtils.setField(controller,"runs",runs);
        conditions=mock(FieldConditions.class);ReflectionTestUtils.setField(controller,"conditions",conditions);
        ReflectionTestUtils.setField(controller,"names",mock(FieldNameSchema.class));
        CropTypeService cropTypes=mock(CropTypeService.class);CropType wheat=new CropType();wheat.setCropId(5L);wheat.setCropName("小麦");when(cropTypes.fetchById(5L)).thenReturn(wheat);ReflectionTestUtils.setField(controller,"cropTypes",cropTypes);
        ReflectionTestUtils.setField(controller,"schema",mock(GrowthRecordSchema.class));
        ReflectionTestUtils.setField(controller,"jdbc",mock(org.springframework.jdbc.core.JdbcTemplate.class));
        org.springframework.transaction.support.TransactionTemplate tx=mock(org.springframework.transaction.support.TransactionTemplate.class);
        when(tx.execute(any())).thenAnswer(inv->((org.springframework.transaction.support.TransactionCallback<?>)inv.getArgument(0)).doInTransaction(mock(org.springframework.transaction.TransactionStatus.class)));
        ReflectionTestUtils.setField(controller,"transactions",tx);
        session = new MockHttpSession(); FarmerUser farmer = new FarmerUser(); farmer.setFarmerId(7L); session.setAttribute("farmerUser", farmer);
        LandPlot plot = new LandPlot(); plot.setPlotId(1L); plot.setFarmerId(7L); plot.setCropId(4L); when(plots.fetchById(1L)).thenReturn(plot);
    }
    @Test void anotherFarmersRecordsCannotBeReadOrWritten() {
        plots.fetchById(1L).setFarmerId(8L);
        assertThrows(BizException.class, () -> controller.records(1L, session));
        assertThrows(BizException.class, () -> controller.record(1L, new FarmerNotebookController.RecordInput(), session));
        verifyNoInteractions(growth);
    }
    @Test void recordUsesServerOwnedCropAndOperator() {
        FarmerNotebookController.RecordInput input = new FarmerNotebookController.RecordInput(); input.stage="浇水记录"; input.description="今天上午浇水，未测量土壤水分";
        controller.record(1L, input, session);
        verify(growth).addAt(eq(1L),eq(4L),eq(input.stage),eq(input.description),isNull(),eq("农户自报#7"),any(java.util.Date.class));
    }
    @Test void assistanceIsAvailableForObservationNotOnlyFertilization() {
        ServiceOrderService orders=mock(ServiceOrderService.class);ReflectionTestUtils.setField(controller,"orders",orders);
        FarmerNotebookController.RecordInput input=new FarmerNotebookController.RecordInput();input.stage="日常观察";input.description="叶背发现虫卵，需要协助核实";input.requestInspection=true;
        controller.record(1L,input,session);
        verify(orders).submit(eq(7L),eq(1L),eq("人工协助"),contains("日常观察"));
    }
    @Test void realIdlePlotRegistrationHasNoPresentationDrivenCap() {
        LandPlot idle=new LandPlot();idle.setPlotStatus(0);when(plots.fetchByFarmerId(7L)).thenReturn(java.util.Arrays.asList(idle,idle,idle));
        FarmerNotebookController.FieldInput input=new FarmerNotebookController.FieldInput();input.name="收获后休耕田";input.soil="壤土";input.area=BigDecimal.ONE;
        assertDoesNotThrow(()->controller.create(input,session));
        verify(plots).saveLandPlot(argThat(p->p.getCropId()==null&&p.getFarmerId().equals(7L)));
    }
    @Test void fertilizerRecordCreatesInspectionOnlyWhenRequested() {
        ServiceOrderService orders = mock(ServiceOrderService.class);
        ReflectionTestUtils.setField(controller, "orders", orders);
        FarmerNotebookController.RecordInput input = new FarmerNotebookController.RecordInput();
        input.stage = "施肥记录";
        input.description = "请检查施肥后的长势";
        controller.record(1L, input, session);
        verifyNoInteractions(orders);
        input.requestInspection = true;
        controller.record(1L, input, session);
        verify(orders).submit(7L, 1L, "人工协助", "人工协助请求（施肥记录）：请检查施肥后的长势");
    }
    @Test void linkedAdviceKeepsSuggestionSeparateFromActualObservation() {
        AgentRun source=new AgentRun();source.id="source-run";source.plotId=1L;source.cropId=4L;source.status="care_saved";source.plan=new AgentRun.Plan();source.plan.actions.add("观察根区有无积水");when(runs.get(source.id,7L)).thenReturn(source);
        FarmerNotebookController.RecordInput input=new FarmerNotebookController.RecordInput();input.stage="建议反馈";input.description="还没有执行，准备明早查看";input.sourceRunId=source.id;input.actionIndex=0;
        controller.record(1L,input,session);
        verify(growth).addAt(eq(1L),eq(4L),eq("建议反馈"),argThat(text->text.contains("建议不代表已执行") && text.contains("实际自报：还没有执行")),isNull(),eq("农户自报#7"),any(java.util.Date.class));
    }
    @Test void linkedAdviceRejectsAnotherPlotChangedCropAndInvalidStep() {
        AgentRun source=new AgentRun();source.plotId=2L;source.cropId=4L;source.status="care_saved";source.plan=new AgentRun.Plan();source.plan.actions.add("观察");when(runs.get("source",7L)).thenReturn(source);
        FarmerNotebookController.RecordInput input=new FarmerNotebookController.RecordInput();input.stage="建议反馈";input.description="观察情况";input.sourceRunId="source";input.actionIndex=0;
        assertThrows(BizException.class,()->controller.record(1L,input,session));
        source.plotId=1L;source.cropId=99L;assertThrows(BizException.class,()->controller.record(1L,input,session));
        source.cropId=4L;input.actionIndex=99;assertThrows(BizException.class,()->controller.record(1L,input,session));verifyNoInteractions(growth);
    }
    @Test void fieldOwnerAndFallowStateAreSetOnServer() {
        FarmerNotebookController.FieldInput input = new FarmerNotebookController.FieldInput(); input.name="我的南边地"; input.soil="待确认"; input.area=BigDecimal.ONE;
        controller.create(input, session);
        verify(plots).saveLandPlot(argThat(p -> p.getFarmerId().equals(7L) && p.getPlotStatus()==0 && p.getCropId()==null));
    }
    @Test void unauthenticatedRequestCannotCreateField() {
        assertThrows(BizException.class, () -> controller.create(new FarmerNotebookController.FieldInput(), new MockHttpSession()));
        verifyNoInteractions(plots, growth);
    }
    @Test void fieldConditionsAreBoundToSessionOwnerAndRegisteredCrop(){FieldConditions.Input input=new FieldConditions.Input();input.region="山东";controller.saveConditions(1L,input,session);verify(conditions).save(1L,7L,4L,input);plots.fetchById(1L).setFarmerId(8L);assertThrows(BizException.class,()->controller.conditions(1L,session));assertThrows(BizException.class,()->controller.saveConditions(1L,input,session));verifyNoMoreInteractions(conditions);}
}
