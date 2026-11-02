package com.zhongjie.farm.agent;

import com.zhongjie.farm.entity.GrowthRecord;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/** The journal is append-only; model context uses this crop cycle and effective corrections. */
public final class CropJournal {
    public static final String START="本茬开始", END="本茬结束";
    private static final Pattern CORRECTION=Pattern.compile("^更正记录 #(\\d+)（原记录保留）：");
    private CropJournal() {}
    public static long currentSince(List<GrowthRecord> source) {
        if(source==null)return 0;
        return source.stream().filter(r->START.equals(r.getStage()) || END.equals(r.getStage()) ||
            (FieldConditions.RECORD_STAGE.equals(r.getStage()) && r.getDescription()!=null && r.getDescription().contains("作物登记变更后重置")))
            .max(Comparator.comparing(r->r.getRecordId()==null?0:r.getRecordId()))
            .map(r->r.getCreateTime()!=null?r.getCreateTime().getTime():r.getRecordTime()==null?0:r.getRecordTime().getTime()).orElse(0L);
    }
    public static List<GrowthRecord> recent(List<GrowthRecord> source,Long cropId,int limit) {
        if(source==null)return Collections.emptyList();
        long boundary=source.stream().filter(r->START.equals(r.getStage()) || END.equals(r.getStage()) ||
            (FieldConditions.RECORD_STAGE.equals(r.getStage()) && r.getDescription()!=null && r.getDescription().contains("作物登记变更后重置")))
            .map(GrowthRecord::getRecordId).filter(Objects::nonNull).mapToLong(Long::longValue).max().orElse(0);
        Map<Long,GrowthRecord> corrections=new HashMap<>();
        source.stream().sorted(Comparator.comparing(r->r.getRecordId()==null?0:r.getRecordId())).forEach(r->{
            if("记录更正".equals(r.getStage()) && r.getDescription()!=null) {
                Matcher m=CORRECTION.matcher(r.getDescription());
                if(m.find())corrections.put(Long.valueOf(m.group(1)),r);
            }
        });
        List<GrowthRecord> effective=new ArrayList<>();
        for(GrowthRecord r:source) {
            if(r.getRecordId()==null || r.getRecordId()<=boundary || !Objects.equals(cropId,r.getCropId()) ||
                FieldConditions.RECORD_STAGE.equals(r.getStage()) || "记录更正".equals(r.getStage()))continue;
            GrowthRecord correction=corrections.get(r.getRecordId());
            if(correction!=null) {
                GrowthRecord copy=new GrowthRecord();copy.setRecordId(r.getRecordId());copy.setCropId(r.getCropId());copy.setPlotId(r.getPlotId());
                copy.setRecordTime(r.getRecordTime());copy.setCreateTime(correction.getCreateTime());copy.setStage(r.getStage());copy.setOperator(r.getOperator());
                copy.setImage(r.getImage());copy.setPlotCode(r.getPlotCode());copy.setCropName(r.getCropName());
                copy.setDescription("已更正，以此内容为准："+CORRECTION.matcher(correction.getDescription()).replaceFirst(""));effective.add(copy);
            } else effective.add(r);
        }
        return effective.stream().sorted(Comparator.comparing(GrowthRecord::getRecordTime,Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(GrowthRecord::getRecordId).reversed())
            .limit(limit).sorted(Comparator.comparing(GrowthRecord::getRecordTime,Comparator.nullsFirst(Comparator.naturalOrder())).thenComparing(GrowthRecord::getRecordId)).collect(Collectors.toList());
    }
}
