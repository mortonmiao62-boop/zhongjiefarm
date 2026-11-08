package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.service.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlantingStartTest {
    TomatoAgentServiceTest f;PlantingAdvisor advisor;FieldConditions conditions;AgentRun run;PlantingAdvisor.StartInput input;
    @BeforeEach void setup() throws Exception {
        f=new TomatoAgentServiceTest();f.setup();
        f.jdbc.execute("CREATE TABLE land_plot(plot_id BIGINT PRIMARY KEY,farmer_id BIGINT,crop_id BIGINT,plot_status INT,plot_area DECIMAL(10,2))");
        f.jdbc.execute("INSERT INTO land_plot VALUES(1,7,NULL,0,2.4)");
        f.jdbc.execute("CREATE TABLE test_journal(stage VARCHAR(30))");
        when(f.plots.fetchById(1L)).thenAnswer(inv->f.jdbc.queryForObject("SELECT * FROM land_plot WHERE plot_id=1",(rs,n)->{
            LandPlot p=new LandPlot();p.setPlotId(1L);p.setFarmerId(rs.getLong("farmer_id"));p.setCropId((Long)rs.getObject("crop_id"));p.setPlotStatus(rs.getInt("plot_status"));p.setPlotArea(rs.getBigDecimal("plot_area"));return p;
        }));
        doAnswer(inv->{LandPlot p=inv.getArgument(0);f.jdbc.update("UPDATE land_plot SET crop_id=?,plot_status=? WHERE plot_id=?",p.getCropId(),p.getPlotStatus(),p.getPlotId());return null;}).when(f.plots).modifyLandPlot(any());
        advisor=new PlantingAdvisor();set("store",f.store);set("plots",f.plots);set("jdbc",f.jdbc);
        set("crops",ReflectionTestUtils.getField(f.agent,"crops"));set("journalSchema",mock(GrowthRecordSchema.class));
        GrowthRecordService growth=mock(GrowthRecordService.class);
        doAnswer(inv->{f.jdbc.update("INSERT INTO test_journal VALUES(?)",(String)inv.getArgument(2));return null;}).when(growth).addAt(any(),any(),any(),any(),any(),any(),any());set("growth",growth);
        conditions=mock(FieldConditions.class);set("fieldConditions",conditions);
        run=new AgentRun();run.createdAt=System.currentTimeMillis();run.id=UUID.randomUUID().toString();run.farmerId=7L;run.plotId=1L;run.mode="planting";run.status="planting_saved";run.planting=new AgentRun.PlantingProposal();run.planting.selectedCropId=4L;run.plantingConditions=new AgentRun.PlantingConditions();run.plantingConditions.area=new BigDecimal("2.4");run.contextFingerprint=AdviceContext.fingerprint(f.plots.fetchById(1L),Collections.emptyList());f.store.insert(run);
        input=new PlantingAdvisor.StartInput();input.revision=1;input.occurredAt=System.currentTimeMillis()-86400000;
    }
    void set(String key,Object value){ReflectionTestUtils.setField(advisor,key,value);}
    @AfterEach void cleanup(){f.cleanup();}
    @Test void explicitStartUpdatesFieldAndJournalsOnceAcrossRetry(){
        assertNull(f.plots.fetchById(1L).getCropId());
        assertEquals(input.occurredAt,advisor.start(run.id,7L,input).planting.startedAt);
        advisor.start(run.id,7L,input);
        assertEquals(4L,f.plots.fetchById(1L).getCropId());assertEquals(1,f.plots.fetchById(1L).getPlotStatus());
        assertEquals(2,f.jdbc.queryForObject("SELECT COUNT(*) FROM test_journal",Integer.class));
    }
    @Test void rollbackKeepsPlanFieldAndJournalConsistent(){
        doThrow(new IllegalStateException("journal unavailable")).when(conditions).resetForCropChange(any(),any(),any());
        assertThrows(IllegalStateException.class,()->advisor.start(run.id,7L,input));
        assertNull(f.plots.fetchById(1L).getCropId());assertEquals(0,f.store.get(run.id,7L).planting.startedAt);
        assertEquals(0,f.jdbc.queryForObject("SELECT COUNT(*) FROM test_journal",Integer.class));
    }
    @Test void refusesForeignOwnerVirtualTargetPartialAreaAndFutureDate(){
        assertThrows(BizException.class,()->advisor.start(run.id,8L,input));
        run.plotId=null;f.store.save(run);assertThrows(BizException.class,()->advisor.start(run.id,7L,input));
        run.plotId=1L;run.plantingConditions.area=BigDecimal.ONE;f.store.save(run);assertThrows(BizException.class,()->advisor.start(run.id,7L,input));
        input.occurredAt=System.currentTimeMillis()+86400000;assertThrows(BizException.class,()->advisor.start(run.id,7L,input));
    }
}
