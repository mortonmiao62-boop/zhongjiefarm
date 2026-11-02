package com.zhongjie.farm.agent;

import com.zhongjie.farm.entity.GrowthRecord;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CropJournalTest {
    GrowthRecord row(long id,long crop,String stage,String description,long time){
        GrowthRecord r=new GrowthRecord();r.setRecordId(id);r.setCropId(crop);r.setStage(stage);r.setDescription(description);r.setRecordTime(new Date(time));return r;
    }
    @Test void readsLatestRecordsInChronologicalOrderRatherThanFirstEntries(){
        List<GrowthRecord> rows=new ArrayList<>();for(int i=1;i<=20;i++)rows.add(row(i,1,"浇水记录","记录"+i,i));
        List<GrowthRecord> result=CropJournal.recent(rows,1L,3);
        assertEquals(Arrays.asList(18L,19L,20L),Arrays.asList(result.get(0).getRecordId(),result.get(1).getRecordId(),result.get(2).getRecordId()));
    }
    @Test void sameCropInNewCycleDoesNotReuseOldCycleOrAnotherCrop(){
        List<GrowthRecord> rows=Arrays.asList(row(1,1,"日常观察","旧茬",1),row(2,1,CropJournal.START,"新茬",2),row(3,2,"施肥记录","其他作物",3),row(4,1,"日常观察","当前茬",4));
        assertEquals("当前茬",CropJournal.recent(rows,1L,12).get(0).getDescription());assertEquals(1,CropJournal.recent(rows,1L,12).size());
    }
    @Test void latestCorrectionReplacesEffectiveTextWithoutMutatingOriginal(){
        GrowthRecord original=row(1,1,"浇水记录","已浇水",1);
        List<GrowthRecord> rows=Arrays.asList(original,row(2,1,"记录更正","更正记录 #1（原记录保留）：尚未浇水",2),row(3,1,"记录更正","更正记录 #1（原记录保留）：昨天已浇水",3));
        List<GrowthRecord> result=CropJournal.recent(rows,1L,12);
        assertEquals(1,result.size());assertTrue(result.get(0).getDescription().contains("昨天已浇水"));assertEquals("已浇水",original.getDescription());
    }
    @Test void conditionResetSeparatesLegacyCropChangesAndIsNotFarmingEvidence(){
        List<GrowthRecord> rows=Arrays.asList(row(1,1,"施肥记录","旧登记",1),row(2,1,FieldConditions.RECORD_STAGE,"作物登记变更后重置，待农户填写",2),row(3,1,"日常观察","新观察",3));
        assertEquals(1,CropJournal.recent(rows,1L,12).size());assertEquals("新观察",CropJournal.recent(rows,1L,12).get(0).getDescription());
    }
}
