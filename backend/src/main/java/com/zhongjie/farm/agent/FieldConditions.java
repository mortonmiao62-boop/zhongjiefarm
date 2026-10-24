package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.service.GrowthRecordService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.time.LocalDate;
import java.util.*;

/** Crop-bound farmer declarations, appended to the existing record journal. */
@Service
public class FieldConditions {
    public static final String RECORD_STAGE="地块条件更新";
    @Resource private GrowthRecordService growth;
    private final ObjectMapper json=new ObjectMapper();
    public static class Input { public String region, growingMethod, growthStage, waterSource, sowingDate, variety; }
    public static class Snapshot extends Input { public Long cropId; public long updatedAt; public String source="农户自报，非实测"; }
    public Snapshot read(Long plotId,Long farmerId,Long cropId) { return read(growth.byPlot(plotId),farmerId,cropId); }
    public Snapshot read(List<GrowthRecord> records,Long farmerId,Long cropId) {
        if(records==null)return null;
        return records.stream().filter(r->RECORD_STAGE.equals(r.getStage()) && ("农户自报#"+farmerId).equals(r.getOperator()) && Objects.equals(cropId,r.getCropId()))
            .sorted(Comparator.comparing(GrowthRecord::getRecordId,Comparator.nullsLast(Comparator.reverseOrder())))
            .map(r->{try {Snapshot s=json.readValue(r.getDescription(),Snapshot.class);return Objects.equals(cropId,s.cropId)?s:null;}catch(Exception invalid){return null;}})
            .filter(Objects::nonNull).findFirst().orElse(null);
    }
    public Snapshot save(Long plotId,Long farmerId,Long cropId,Input input) {
        if(input==null)throw BizException.wrongParam("请填写田块条件，未知的项目可以留空");
        Snapshot snapshot=new Snapshot();snapshot.cropId=cropId;snapshot.updatedAt=System.currentTimeMillis();
        snapshot.region=clean(input.region,80);snapshot.growthStage=clean(input.growthStage,60);snapshot.waterSource=clean(input.waterSource,100);snapshot.variety=clean(input.variety,60);
        snapshot.growingMethod=clean(input.growingMethod,20);
        if(!Arrays.asList("","待确认","露地","大棚","日光温室","其他设施").contains(snapshot.growingMethod))throw BizException.wrongParam("种植方式选项无效");
        snapshot.sowingDate=clean(input.sowingDate,10);
        if(!snapshot.sowingDate.isEmpty())try {if(LocalDate.parse(snapshot.sowingDate).isAfter(LocalDate.now()))throw new IllegalArgumentException();}catch(Exception invalid){throw BizException.wrongParam("播种或移栽日期应为已发生的实际日期，未知可留空");}
        append(plotId,farmerId,snapshot);
        return snapshot;
    }
    public void resetForCropChange(Long plotId,Long farmerId,Long cropId) {
        Snapshot snapshot=new Snapshot();snapshot.cropId=cropId;snapshot.updatedAt=System.currentTimeMillis();snapshot.source="作物登记变更后重置，待农户填写";
        append(plotId,farmerId,snapshot);
    }
    private void append(Long plotId,Long farmerId,Snapshot snapshot) {
        try {growth.add(plotId,snapshot.cropId,RECORD_STAGE,json.writeValueAsString(snapshot),null,"农户自报#"+farmerId);}catch(BizException e){throw e;}catch(Exception e){throw new IllegalStateException("田块条件保存失败，请重试");}
    }
    private String clean(String value,int max){String text=value==null?"":value.trim();if(text.length()>max)throw BizException.wrongParam("田块条件文字过长");return text;}
}
