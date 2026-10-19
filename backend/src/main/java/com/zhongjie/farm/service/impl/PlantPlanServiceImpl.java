package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.CropType;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.PlantPlan;
import com.zhongjie.farm.mapper.CropTypeMapper;
import com.zhongjie.farm.mapper.GrowthRecordMapper;
import com.zhongjie.farm.mapper.LandPlotMapper;
import com.zhongjie.farm.mapper.PlantPlanMapper;
import com.zhongjie.farm.service.BailianAiService;
import com.zhongjie.farm.service.PlantPlanService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 * 种植方案业务层实现类
 * <p>基于地块作物信息与真实农事记录，结合规则引擎生成最优可复用种植方案，并可选择调用百炼 AI 对方案进行自然语言润色。</p>
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class PlantPlanServiceImpl implements PlantPlanService {

    /** 种植方案数据访问层 */
    @Resource private PlantPlanMapper plantPlanMapper;
    /** 地块数据访问层 */
    @Resource private LandPlotMapper landPlotMapper;
    /** 作物类型数据访问层 */
    @Resource private CropTypeMapper cropTypeMapper;
    /** 溯源生长记录数据访问层 */
    @Resource private GrowthRecordMapper growthRecordMapper;
    /** 百炼 AI 服务 */
    @Resource private BailianAiService bailianAiService;

    /** 是否启用 AI 润色 */
    @Value("${ai.polish.enabled:false}")
    private boolean polishEnabled;

    /**
     * 根据地块查询种植方案列表
     *
     * @param plotId 地块ID
     * @return 种植方案列表
     */
    @Override
    public List<PlantPlan> list(Long plotId) {
        return plantPlanMapper.selectPage(plotId);
    }

    /**
     * 查询指定农户的种植方案列表
     *
     * @param farmerId 农户ID
     * @return 种植方案列表
     */
    @Override
    public List<PlantPlan> listByFarmer(Long farmerId) {
        return plantPlanMapper.selectByFarmer(farmerId);
    }

    /**
     * 查询公开的标杆方案列表
     *
     * @return 公开种植方案列表
     */
    @Override
    public List<PlantPlan> listPublic() {
        return plantPlanMapper.selectPublic();
    }

    /**
     * 查询种植方案详情
     *
     * @param planId 方案ID
     * @return 种植方案详情
     */
    @Override
    public PlantPlan detail(Long planId) {
        return plantPlanMapper.selectById(planId);
    }

    /**
     * 删除种植方案
     *
     * @param planId 方案ID
     */
    @Override
    public void remove(Long planId) {
        plantPlanMapper.deleteById(planId);
    }

    /**
     * 生成最优可复用种植方案
     * <p>根据地块、作物及历史农事记录，按生育期、环境、水肥、病虫害、采收五个维度组装方案文案，落库后返回。</p>
     *
     * @param plotId      地块ID
     * @param qualityFlag 品质标志(1=优良批次)
     * @param publicFlag  公开标志(1=公开到标杆方案库)
     * @return 生成的种植方案
     */
    @Override
    @Transactional
    public PlantPlan generate(Long plotId, Integer qualityFlag, Integer publicFlag) {
        if (plotId == null) throw BizException.wrongParam("请选择地块");
        LandPlot plot = landPlotMapper.selectById(plotId);
        if (plot == null) throw BizException.notFound("地块");
        CropType crop = plot.getCropId() != null ? cropTypeMapper.selectById(plot.getCropId()) : null;
        List<GrowthRecord> records = growthRecordMapper.selectByPlotId(plotId);
        records.sort(new Comparator<GrowthRecord>() {
            @Override
            public int compare(GrowthRecord a, GrowthRecord b) {
                if (a.getRecordTime() == null) return 1;
                if (b.getRecordTime() == null) return -1;
                return a.getRecordTime().compareTo(b.getRecordTime());
            }
        });

        int flag = (qualityFlag != null && qualityFlag == 1) ? 1 : 0;
        int pub = (publicFlag != null && publicFlag == 1) ? 1 : 0;
        String cropName = crop != null ? crop.getCropName() : "该地块作物";
        String title = cropName + "·最优可复用种植方案";

        StringBuilder sb = new StringBuilder();
        sb.append("【").append(cropName).append("】最优可复用种植方案\n");
        sb.append("地块：").append(plot.getPlotCode())
          .append("｜面积：").append(plot.getPlotArea()).append(" 亩")
          .append("｜土壤：").append(plot.getSoilType() == null ? "壤土" : plot.getSoilType()).append("\n");
        if (crop != null) {
            sb.append("生长周期：约 ").append(crop.getGrowthDays()).append(" 天")
              .append("｜适宜温度 ").append(crop.getTempMin()).append("~").append(crop.getTempMax()).append("℃")
              .append("｜适宜湿度 ").append(crop.getHumidityMin()).append("~").append(crop.getHumidityMax()).append("%\n");
        }
        sb.append("品质评级：").append(flag == 1 ? "优良批次（标杆方案）" : "常规批次").append("\n");
        sb.append("生成时间：").append(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date())).append("\n");
        sb.append("──────────────────────────\n");

        // 一、生育期安排
        sb.append("一、生育期安排（基于真实农事记录）\n");
        if (records.isEmpty()) {
            sb.append("  该地块暂无农事记录，建议按 ").append(cropName).append(" 标准生育期管理。\n");
        } else {
            for (int i = 0; i < records.size(); i++) {
                GrowthRecord r = records.get(i);
                sb.append("  ").append(i + 1).append(". ").append(r.getStage())
                  .append("（").append(fmt(r.getRecordTime())).append("）");
                if (r.getDescription() != null && !r.getDescription().isEmpty())
                    sb.append("：").append(r.getDescription());
                sb.append("\n");
            }
            sb.append("  阶段间隔参考：");
            for (int i = 1; i < records.size(); i++) {
                long d = daysBetween(records.get(i - 1).getRecordTime(), records.get(i).getRecordTime());
                if (d >= 0) sb.append(records.get(i - 1).getStage()).append("→").append(records.get(i).getStage()).append(" 约 ").append(d).append(" 天；");
            }
            sb.append("\n");
        }

        // 二、环境管理
        sb.append("二、环境管理\n");
        if (crop != null) {
            sb.append("  · 温度：").append(crop.getTempMin()).append("~").append(crop.getTempMax()).append("℃\n");
            sb.append("  · 湿度：").append(crop.getHumidityMin()).append("~").append(crop.getHumidityMax()).append("%\n");
            sb.append("  · 光照：").append(crop.getLightMin()).append("~").append(crop.getLightMax()).append(" lux\n");
        } else {
            sb.append("  · 按常规露地种植环境管理。\n");
        }

        // 三、水肥管理
        sb.append("三、水肥管理要点\n");
        List<String> water = extract(records, new String[]{"水", "浇", "灌", "肥"});
        if (!water.isEmpty()) {
            for (String s : water) sb.append("  · ").append(s).append("\n");
        } else {
            sb.append("  · 根据土壤墒情适时灌溉，保持适宜湿度。\n");
        }
        if (crop != null && crop.getDroughtThreshold() != null && crop.getFloodThreshold() != null) {
            sb.append("  · 干旱阈值 ").append(crop.getDroughtThreshold()).append("mm、洪涝阈值 ").append(crop.getFloodThreshold()).append("mm，据此调控水分。\n");
        }

        // 四、病虫害防治
        sb.append("四、病虫害防治\n");
        List<String> pest = extract(records, new String[]{"虫", "病", "防", "药"});
        if (!pest.isEmpty()) {
            for (String s : pest) sb.append("  · ").append(s).append("\n");
        } else {
            sb.append("  · 定期巡查，发现病虫害及时绿色防控。\n");
        }

        // 五、采收与品质
        sb.append("五、采收与品质标准\n");
        if (flag == 1) sb.append("  · 本批次已标记【品质优良】，作为可复用标杆方案推荐。\n");
        sb.append("  · 严格按成熟标准采收，采后及时保鲜储运，保持品质。\n");

        PlantPlan plan = new PlantPlan();
        plan.setPlotId(plotId);
        plan.setCropId(plot.getCropId());
        plan.setQualityFlag(flag);
        plan.setPublicFlag(pub);
        plan.setPlanTitle(title);
        plan.setPlanContent(polish(sb.toString()));
        plantPlanMapper.insertOne(plan);
        return plantPlanMapper.selectById(plan.getPlanId());
    }

    /**
     * 从农事记录描述中提取包含指定关键词的记录
     *
     * @param records 农事记录列表
     * @param keys    需要匹配的关键词数组
     * @return 命中的阶段与描述文本列表
     */
    private List<String> extract(List<GrowthRecord> records, String[] keys) {
        List<String> out = new ArrayList<>();
        for (GrowthRecord r : records) {
            String d = r.getDescription();
            if (d == null) continue;
            for (String k : keys) {
                if (d.contains(k)) { out.add(r.getStage() + "：" + d); break; }
            }
        }
        return out;
    }

    /**
     * 格式化日期为 yyyy-MM-dd 字符串
     *
     * @param d 日期
     * @return 格式化后的日期文本，日期为空时返回 --
     */
    private String fmt(Date d) {
        return d == null ? "--" : new SimpleDateFormat("yyyy-MM-dd").format(d);
    }

    /**
     * 计算两个日期相差的天数
     *
     * @param a 起始日期
     * @param b 结束日期
     * @return 相差天数，任一日期为空时返回 -1
     */
    private long daysBetween(Date a, Date b) {
        if (a == null || b == null) return -1;
        return Math.round((b.getTime() - a.getTime()) / (1000.0 * 60 * 60 * 24));
    }

    /**
     * AI 润色兜底：核心事实由规则引擎生成（保证准确、离线可用），
     * 再尝试用百炼做自然语言润色；失败或返回过短则回退到规则原文。
     */
    private String polish(String raw) {
        if (!polishEnabled) return raw;
        try {
            String prompt = "请把下面的农作物种植方案润色成更专业、条理清晰、适合农户阅读的中文方案，"
                    + "严格保留其中所有数据（温度、湿度、光照、天数、地块编号、面积等）不变，不要新增或编造任何数据：\n\n" + raw;
            String out = bailianAiService.ask(prompt);
            if (out != null && out.trim().length() >= raw.length() / 2) return out.trim();
        } catch (Exception e) {
            // 润色失败不影响主流程
        }
        return raw;
    }
}
