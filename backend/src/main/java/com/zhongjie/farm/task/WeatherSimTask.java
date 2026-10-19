package com.zhongjie.farm.task;

import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import com.zhongjie.farm.service.RealWeatherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 环境数据模拟定时任务类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Component
public class WeatherSimTask {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(WeatherSimTask.class);
    /** 地块数据访问对象 */
    @Resource private LandPlotMapper landPlotMapper;
    /** 作物类型数据访问对象 */
    @Resource private CropTypeMapper cropTypeMapper;
    /** 环境数据访问对象 */
    @Resource private SimWeatherMapper simWeatherMapper;
    /** 预警记录数据访问对象 */
    @Resource private WarnRecordMapper warnRecordMapper;
    /** 真实天气服务 */
    @Resource private RealWeatherService realWeather;

    /**
     * 每小时整点执行，并在启动延迟10秒后首次执行
     */
    @Scheduled(cron = "0 0 * * * ?")
    @javax.annotation.PostConstruct
    public void init() { new Thread(() -> { try { Thread.sleep(10000); seedRecentDays(7); hourlySimulate(); } catch (Exception e) { log.warn("启动任务异常: {}", e.getMessage()); } }).start(); }
    /**
     * 执行一次环境数据模拟：拉取真实天气或按季节均值生成，并检测预警
     */
    @Transactional(rollbackFor = Exception.class)
    public void hourlySimulate() {
        List<LandPlot> plots = landPlotMapper.selectActivePlots();
        if (plots == null || plots.isEmpty()) return;

        Map<Long, CropType> cropMap = new HashMap<>();
        Map<Long, Long> plotCrop = new HashMap<>();
        for (LandPlot p : plots) {
            if (p.getCropId() != null && !cropMap.containsKey(p.getCropId()))
                cropMap.put(p.getCropId(), cropTypeMapper.selectById(p.getCropId()));
            plotCrop.put(p.getPlotId(), p.getCropId());
        }

        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Calendar cal = Calendar.getInstance();
        int mon = cal.get(Calendar.MONTH) + 1, hr = cal.get(Calendar.HOUR_OF_DAY);
        Date now = new Date();

        // 按地块坐标分别拉取真实天气；同一坐标复用结果，无坐标或失败则回退季节均值
        Map<String, RealWeatherService.WeatherNow> weatherCache = new HashMap<>();

        List<SimWeather> batch = new ArrayList<>(plots.size());
        int idx = 0;
        for (LandPlot p : plots) {
            CropType c = cropMap.get(p.getCropId());
            if (c == null) continue;
            RealWeatherService.WeatherNow real = null;
            if (p.getPlotLat() != null && p.getPlotLng() != null) {
                String loc = p.getPlotLat().toPlainString() + ":" + p.getPlotLng().toPlainString();
                if (weatherCache.containsKey(loc)) {
                    real = weatherCache.get(loc);
                } else {
                    try { real = realWeather.fetchNow(loc); } catch (Exception ignore) {}
                    weatherCache.put(loc, real);
                }
            }
            if (real != null) { batch.add(makeFromReal(p.getPlotId(), now, c, real, idx, hr, rng)); }
            else { batch.add(makeOne(p.getPlotId(), now, c, mon, hr, rng)); }
            idx++;
        }
        saveInBatches(batch, 200);

        List<WarnRecord> warns = new ArrayList<>();
        for (SimWeather w : batch) {
            Long cid = plotCrop.get(w.getPlotId());
            CropType c = cropMap.get(cid);
            if (c == null) continue;
            List<WarnRecord> ws = checkWarn(w, c);
            if (!ws.isEmpty()) {
                warns.addAll(ws);
                int top = 0;
                for (WarnRecord wr : ws) if (wr.getWarnGrade() > top) top = wr.getWarnGrade();
                simWeatherMapper.updateWarnLevel(w.getWeatherId(), top);
            }
        }
        if (!warns.isEmpty()) {
            List<List<WarnRecord>> chunks = splitList(warns, 200);
            for (List<WarnRecord> chunk : chunks) warnRecordMapper.insertBatch(chunk);
            log.info("本轮实时预警{}条/{}个地块", warns.size(), plots.size());
        }
    }

    /**
     * 启动时补齐最近若干天的历史环境数据（若缺失），确保数据总览趋势图有数据可展示
     *
     * @param days 需要覆盖的天数
     */
    public void seedRecentDays(int days) {
        try {
            // 每次启动先清空再补种，避免旧数据时间漂移导致折线图空
            simWeatherMapper.deleteAll();
            List<LandPlot> plots = landPlotMapper.selectActivePlots();
            if (plots == null || plots.isEmpty()) return;
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            List<SimWeather> batch = new ArrayList<>();
            for (LandPlot p : plots) {
                CropType c = p.getCropId() != null ? cropTypeMapper.selectById(p.getCropId()) : null;
                if (c == null) continue;
                for (int h = 0; h < days * 24; h += 3) {
                    Date t = new Date(System.currentTimeMillis() - (days * 24L - h) * 3600_000L);
                    Calendar tc = Calendar.getInstance();
                    tc.setTime(t);
                    batch.add(makeOne(p.getPlotId(), t, c, tc.get(Calendar.MONTH) + 1, tc.get(Calendar.HOUR_OF_DAY), rng));
                }
            }
            saveInBatches(batch, 200);
            log.info("启动补种最近{}天环境数据{}条", days, batch.size());
        } catch (Exception e) {
            log.warn("启动补种环境数据异常: {}", e.getMessage());
        }
    }

    /**
     * 基于真实天气API数据生成环境数据，光照根据天气描述智能调整
     *
     * @param plotId 地块ID
     * @param time 模拟时间
     * @param crop 作物类型
     * @param rw 真实天气数据
     * @param idx 地块序号
     * @param hour 当前小时
     * @param rng 随机数生成器
     * @return 环境数据
     */
    private SimWeather makeFromReal(Long plotId, Date time, CropType crop, RealWeatherService.WeatherNow rw, int idx, int hour, ThreadLocalRandom rng) {
        SimWeather w = new SimWeather();
        w.setPlotId(plotId); w.setSimTime(time);
        w.setTemperature(realWeather.varyTemp(rw.temp, idx));
        w.setHumidity(realWeather.varyHumidity(rw.humidity, idx));
        int baseLux;
        if (hour>=6&&hour<=10) baseLux=40000; else if (hour>=11&&hour<=14) baseLux=100000; else if (hour>=15&&hour<=18) baseLux=50000; else if (hour>=19&&hour<=21) baseLux=8000; else baseLux=0;
        // 根据天气描述调节系数: 晴100% / 多云60% / 阴40% / 雨20%
        double wx=1.0;
        if (rw.text!=null){String t=rw.text;if(t.contains("阴"))wx=0.4;else if(t.contains("多云"))wx=0.6;else if(t.contains("雨"))wx=0.2;else if(t.contains("雪"))wx=0.15;}
        w.setLightVal((int)(baseLux*wx*rng.nextDouble(0.8,1.1)));
        w.setRainfall(rw.precip.compareTo(BigDecimal.ZERO)>0?rw.precip:BigDecimal.ZERO);
        w.setWarnLevel(0);
        return w;
    }

    /**
     * 备用方案：基于季节均值生成环境数据
     *
     * @param plotId 地块ID
     * @param time 模拟时间
     * @param crop 作物类型
     * @param month 当前月份
     * @param hour 当前小时
     * @param rng 随机数生成器
     * @return 环境数据
     */
    private SimWeather makeOne(Long plotId, Date time, CropType crop, int month, int hour, ThreadLocalRandom rng) {
        SimWeather w = new SimWeather();
        w.setPlotId(plotId);
        w.setSimTime(time);

        // 以作物适宜范围的中值为基准，叠加季节修正和随机噪声
        BigDecimal midTemp = crop.getTempMin().add(crop.getTempMax()).divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        int season = 0;
        if (month >= 6 && month <= 8) season = rng.nextInt(3, 6);
        else if (month >= 12 || month <= 2) season = rng.nextInt(-5, 1);
        else season = rng.nextInt(-2, 3);
        double tv = midTemp.doubleValue() + season + rng.nextDouble(-3.0, 3.0);
        w.setTemperature(BigDecimal.valueOf(Math.max(-10.0, Math.min(40.0, tv))).setScale(2, RoundingMode.HALF_UP));

        BigDecimal midHum = crop.getHumidityMin().add(crop.getHumidityMax()).divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        double hv = midHum.doubleValue() + rng.nextDouble(-10.0, 10.0);
        w.setHumidity(BigDecimal.valueOf(Math.max(0.0, Math.min(100.0, hv))).setScale(2, RoundingMode.HALF_UP));

        int baseLux;
        if (hour >= 6 && hour <= 10) baseLux = 40000;
        else if (hour >= 11 && hour <= 14) baseLux = 100000;
        else if (hour >= 15 && hour <= 18) baseLux = 50000;
        else if (hour >= 19 && hour <= 21) baseLux = 8000;
        else baseLux = 0;
        w.setLightVal((int) (baseLux * rng.nextDouble(0.7, 1.3)));

        w.setRainfall(rng.nextInt(100) < 30
            ? BigDecimal.valueOf(rng.nextDouble(0.5, 50.0)).setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO);

        w.setWarnLevel(0);
        return w;
    }

    /**
     * 对照作物阈值逐项检测预警
     *
     * @param w 环境数据
     * @param c 作物类型
     * @return 预警记录列表
     */
    private List<WarnRecord> checkWarn(SimWeather w, CropType c) {
        List<WarnRecord> list = new ArrayList<>();
        Long pid = w.getPlotId(), cid = c.getCropId(), wid = w.getWeatherId();

        BigDecimal t = w.getTemperature(), h = w.getHumidity(), rain = w.getRainfall();
        if (t.compareTo(c.getTempMax()) > 0)
            list.add(buildWarn(pid, cid, wid, "高温", c.getTempMax(), t));
        if (t.compareTo(c.getTempMin()) < 0)
            list.add(buildWarn(pid, cid, wid, "低温", c.getTempMin(), t));
        if (h.compareTo(c.getHumidityMax()) > 0)
            list.add(buildWarn(pid, cid, wid, "高湿", c.getHumidityMax(), h));
        if (h.compareTo(c.getHumidityMin()) < 0)
            list.add(buildWarn(pid, cid, wid, "低湿", c.getHumidityMin(), h));
        if (c.getDroughtThreshold() != null && rain.compareTo(BigDecimal.ZERO) == 0 && rain.compareTo(c.getDroughtThreshold()) < 0)
            list.add(buildWarn(pid, cid, wid, "干旱", c.getDroughtThreshold(), rain));
        if (c.getFloodThreshold() != null && rain.compareTo(c.getFloodThreshold()) > 0)
            list.add(buildWarn(pid, cid, wid, "洪涝", c.getFloodThreshold(), rain));
        if (w.getLightVal() < c.getLightMin() || w.getLightVal() > c.getLightMax())
            list.add(buildWarn(pid, cid, wid, "光照异常", BigDecimal.valueOf(c.getLightMin()), BigDecimal.valueOf(w.getLightVal())));

        if (list.size() > 1) {
            int mx = 0;
            for (WarnRecord wr : list) if (wr.getWarnGrade() > mx) mx = wr.getWarnGrade();
            WarnRecord combined = buildWarn(pid, cid, wid, "综合", list.get(0).getTriggerVal(), list.get(0).getRealVal());
            combined.setWarnGrade(Math.min(mx + 1, 3));
            list.clear();
            list.add(combined);
        }
        return list;
    }

    /**
     * 构建一条预警记录
     *
     * @param pid 地块ID
     * @param cid 作物ID
     * @param wid 环境数据ID
     * @param kind 预警类型
     * @param trigger 阈值
     * @param actual 实际值
     * @return 预警记录
     */
    private WarnRecord buildWarn(Long pid, Long cid, Long wid, String kind, BigDecimal trigger, BigDecimal actual) {
        WarnRecord wr = new WarnRecord();
        wr.setPlotId(pid); wr.setCropId(cid); wr.setWeatherId(wid);
        wr.setWarnKind(kind); wr.setTriggerVal(trigger); wr.setRealVal(actual); wr.setDealFlag(0);
        BigDecimal diff = actual.subtract(trigger).abs();
        BigDecimal denom = trigger.abs().compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ONE : trigger.abs();
        BigDecimal ratio = diff.divide(denom, 4, RoundingMode.HALF_UP);
        wr.setWarnGrade(ratio.compareTo(new BigDecimal("0.25")) > 0 ? 3 : ratio.compareTo(new BigDecimal("0.10")) > 0 ? 2 : 1);
        return wr;
    }

    /**
     * 分批保存环境数据
     *
     * @param list 环境数据列表
     * @param size 每批条数
     */
    private void saveInBatches(List<SimWeather> list, int size) {
        for (int i = 0; i < list.size(); i += size)
            simWeatherMapper.insertBatch(list.subList(i, Math.min(i + size, list.size())));
    }

    /**
     * 将预警记录按指定条数拆分为多个批次
     *
     * @param list 预警记录列表
     * @param size 每批条数
     * @return 拆分后的批次列表
     */
    private List<List<WarnRecord>> splitList(List<WarnRecord> list, int size) {
        List<List<WarnRecord>> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size)
            out.add(list.subList(i, Math.min(i + size, list.size())));
        return out;
    }
}
