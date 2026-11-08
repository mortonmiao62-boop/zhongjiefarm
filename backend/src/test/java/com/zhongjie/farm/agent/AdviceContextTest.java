package com.zhongjie.farm.agent;

import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.common.BizException;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdviceContextTest {
    @Test void changedAreaNewRecordsAndCorrectionsInvalidateOldAdvice() {
        LandPlot plot=new LandPlot();plot.setPlotId(1L);plot.setCropId(4L);plot.setPlotArea(BigDecimal.ONE);
        GrowthRecord record=new GrowthRecord();record.setRecordId(1L);record.setDescription("昨天浇水");
        List<GrowthRecord> records=new ArrayList<>();records.add(record);
        AgentRun run=new AgentRun();run.plotId=1L;run.cropId=4L;run.contextFingerprint=AdviceContext.fingerprint(plot,records);
        AdviceContext.requireCurrent(run,plot,records);assertFalse(run.contextChanged);
        record.setDescription("更正：前天浇水");
        assertThrows(BizException.class,()->AdviceContext.requireCurrent(run,plot,records));assertTrue(run.contextChanged);
        record.setDescription("昨天浇水");plot.setPlotArea(new BigDecimal("2"));
        assertThrows(BizException.class,()->AdviceContext.requireCurrent(run,plot,records));
        plot.setPlotArea(BigDecimal.ONE);GrowthRecord fresh=new GrowthRecord();fresh.setRecordId(2L);fresh.setDescription("出现新症状");records.add(fresh);
        assertThrows(BizException.class,()->AdviceContext.requireCurrent(run,plot,records));
    }
    @Test void recordOrderIsStableAndLegacyAdviceIsExplicitlyUnversioned() {
        LandPlot plot=new LandPlot();plot.setCropId(1L);
        GrowthRecord a=new GrowthRecord(),b=new GrowthRecord();a.setRecordId(1L);b.setRecordId(2L);
        assertEquals(AdviceContext.fingerprint(plot,Arrays.asList(a,b)),AdviceContext.fingerprint(plot,Arrays.asList(b,a)));
        AgentRun old=new AgentRun();old.plotId=1L;old.cropId=1L;
        AdviceContext.inspect(old,plot,Collections.emptyList());assertNotNull(old.contextNotice);assertTrue(old.contextChanged);
    }
}
