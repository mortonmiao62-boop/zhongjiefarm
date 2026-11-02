package com.zhongjie.farm.service;

import com.zhongjie.farm.agent.FieldConditions;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.LandPlotMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminFieldDetailServiceTest {
    @Test void detailShowsOnlyCurrentCropAndProjectsNoPrivatePayload() {
        JdbcTemplate jdbc=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
        jdbc.execute("CREATE TABLE ai_agent_run(farmer_id BIGINT,created_at BIGINT,payload TEXT)");
        jdbc.update("INSERT INTO ai_agent_run VALUES(7,3,?),(7,2,?),(7,1,?)",
            "{\"plotId\":1,\"cropId\":1,\"answer\":\"旧小麦建议\"}",
            "{\"plotId\":99,\"cropId\":4,\"answer\":\"别的田块\"}",
            "{\"plotId\":1,\"cropId\":4,\"question\":\"番茄长势\",\"answer\":\"先核实叶背\",\"status\":\"completed\",\"updatedAt\":123,\"privatePhoto\":\"secret\"}");
        LandPlotMapper plots=mock(LandPlotMapper.class);GrowthRecordService growth=mock(GrowthRecordService.class);
        LandPlot plot=new LandPlot();plot.setPlotId(1L);plot.setCropId(4L);plot.setFarmerId(7L);when(plots.selectById(1L)).thenReturn(plot);
        GrowthRecord old=record(1,1,"旧作物施肥","旧记录"),current=record(2,4,"浇水","按实际情况记录");
        GrowthRecord context=record(3,4,FieldConditions.RECORD_STAGE,"{\"cropId\":4,\"growthStage\":\"开花期\",\"updatedAt\":100}");context.setOperator("农户自报#7");
        when(growth.byPlot(1L)).thenReturn(Arrays.asList(old,current,context));
        AdminFieldDetailService service=new AdminFieldDetailService();ReflectionTestUtils.setField(service,"jdbc",jdbc);ReflectionTestUtils.setField(service,"plots",plots);ReflectionTestUtils.setField(service,"growth",growth);ReflectionTestUtils.setField(service,"conditions",new FieldConditions());
        Map<String,Object> detail=service.detail(1);assertEquals("开花期",detail.get("growthStage"));
        assertEquals(1,((List<?>)detail.get("records")).size());
        assertEquals("先核实叶背",((Map<?,?>)detail.get("latestAgent")).get("answer"));
        assertFalse(detail.toString().contains("secret"));assertFalse(detail.toString().contains("旧记录"));
        assertThrows(BizException.class,()->service.detail(404));
    }
    private GrowthRecord record(long id,long crop,String stage,String description) {
        GrowthRecord row=new GrowthRecord();row.setRecordId(id);row.setCropId(crop);row.setStage(stage);row.setDescription(description);row.setRecordTime(new Date(id*1000));return row;
    }
}
