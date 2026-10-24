package com.zhongjie.farm.agent;

import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.service.GrowthRecordService;
import com.zhongjie.farm.common.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class FieldConditionsTest {
    FieldConditions service=new FieldConditions();
    GrowthRecord row(long id,long crop,long owner,String description){GrowthRecord r=new GrowthRecord();r.setRecordId(id);r.setCropId(crop);r.setOperator("农户自报#"+owner);r.setStage(FieldConditions.RECORD_STAGE);r.setDescription(description);return r;}
    @Test void latestMatchingCropAndOwnerWinsWithoutRewritingOldConditions(){
        List<GrowthRecord> records=Arrays.asList(row(1,4,7,"{\"cropId\":4,\"region\":\"山东\"}"),row(3,5,7,"{\"cropId\":5,\"region\":\"旧作物\"}"),row(4,4,8,"{\"cropId\":4,\"region\":\"其他账号\"}"),row(2,4,7,"{\"cropId\":4,\"region\":\"山东泰安\"}"));
        assertEquals("山东泰安",service.read(records,7L,4L).region);assertNull(service.read(records,7L,99L));
    }
    @Test void unknownValuesStayEmptyAndSaveIsAnAppend(){
        GrowthRecordService growth=mock(GrowthRecordService.class);ReflectionTestUtils.setField(service,"growth",growth);
        FieldConditions.Input input=new FieldConditions.Input();input.region="山东泰安";
        FieldConditions.Snapshot saved=service.save(1L,7L,4L,input);assertEquals("",saved.growthStage);assertTrue(saved.updatedAt>0);
        verify(growth).add(eq(1L),eq(4L),eq(FieldConditions.RECORD_STAGE),contains("山东泰安"),isNull(),eq("农户自报#7"));verify(growth,never()).modify(any(),any(),any(),any(),any(),any(),any());
    }
    @Test void futureSowingDatesAndUnknownMethodsAreRejected(){FieldConditions.Input input=new FieldConditions.Input();input.sowingDate="2999-01-01";assertThrows(BizException.class,()->service.save(1L,7L,4L,input));input.sowingDate="";input.growingMethod="随意值";assertThrows(BizException.class,()->service.save(1L,7L,4L,input));}
    @Test void returningToTheSameCropDoesNotResurrectTheOldSeasonConditions() {
        GrowthRecordService growth=mock(GrowthRecordService.class);ReflectionTestUtils.setField(service,"growth",growth);service.resetForCropChange(1L,7L,4L);
        org.mockito.ArgumentCaptor<String> json=org.mockito.ArgumentCaptor.forClass(String.class);verify(growth).add(eq(1L),eq(4L),eq(FieldConditions.RECORD_STAGE),json.capture(),isNull(),eq("农户自报#7"));
        FieldConditions.Snapshot current=service.read(Arrays.asList(row(1,4,7,"{\"cropId\":4,\"growthStage\":\"上一季成熟期\"}"),row(3,4,7,json.getValue())),7L,4L);
        assertNull(current.growthStage);assertTrue(current.source.contains("重置"));
    }
}
