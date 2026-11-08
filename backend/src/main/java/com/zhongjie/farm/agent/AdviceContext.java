package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.entity.LandPlot;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Compare field declarations and journal contents, never live weather polling. */
public final class AdviceContext {
    private AdviceContext() {}
    public static String fingerprint(LandPlot plot,List<GrowthRecord> records) {
        List<GrowthRecord> ordered=new ArrayList<>(records==null?Collections.emptyList():records);
        ordered.sort(Comparator.comparing(GrowthRecord::getRecordId,Comparator.nullsFirst(Comparator.naturalOrder())));
        try {
            Object value=Arrays.asList(plot.getFarmerId(),plot.getCropId(),plot.getPlotStatus(),plot.getPlotCode(),plot.getPlotArea(),plot.getSoilType(),plot.getPlotLng(),plot.getPlotLat(),ordered);
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(new ObjectMapper().writeValueAsString(value).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch(Exception e) {throw new IllegalStateException("无法核对建议使用的田块资料",e);}
    }
    public static void inspect(AgentRun run,LandPlot plot,List<GrowthRecord> records) {
        if(run.plotId==null)return;
        run.contextChanged=run.contextFingerprint==null || plot==null || !Objects.equals(run.cropId,plot.getCropId()) ||
            run.contextFingerprint!=null&&!run.contextFingerprint.equals(fingerprint(plot,records));
        run.contextNotice=run.contextFingerprint==null?"历史建议未记录资料版本，使用前请重新分析核对。":
            run.contextChanged?"分析后田块资料或农事记录已变化，请读取最新资料重新分析；旧建议仅供回看。":null;
        if(!run.contextChanged&&run.createdAt>0&&System.currentTimeMillis()-run.createdAt>86400000L) {
            run.contextChanged=true;run.contextNotice="这份建议已超过24小时，请结合当前田间变化重新分析；仍可补记实际执行情况。";
        }
    }
    public static void requireCurrent(AgentRun run,LandPlot plot,List<GrowthRecord> records) {
        inspect(run,plot,records);
        if(run.contextChanged)throw new BizException(409,run.contextNotice);
    }
}
