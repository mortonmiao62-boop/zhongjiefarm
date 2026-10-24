package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.*;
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
    MockHttpSession session;
    @BeforeEach void setup() {
        controller = new FarmerNotebookController(); plots = mock(LandPlotService.class); growth = mock(GrowthRecordService.class);
        ReflectionTestUtils.setField(controller, "plots", plots); ReflectionTestUtils.setField(controller, "growth", growth);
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
        verify(growth).add(1L,4L,input.stage,input.description,null,"农户自报#7");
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
}
