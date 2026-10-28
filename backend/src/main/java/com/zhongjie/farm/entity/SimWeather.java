package com.zhongjie.farm.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 模拟气象实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class SimWeather {
    /** weather_api / simulated / unavailable / legacy_unknown */
    private String dataSource;
    /** Per-metric sources, provider timestamps and missing-data reasons; never contains credentials. */
    private String sourceInfo;
    /** 气象ID */
    private Long weatherId;
    /** 地块ID */
    private Long plotId;
    /** 模拟时间 */
    private Date simTime;
    /** 温度 */
    private BigDecimal temperature;
    /** 湿度 */
    private BigDecimal humidity;
    /** 光照值 */
    private Integer lightVal;
    /** 降雨量 */
    private BigDecimal rainfall;
    /** 预警等级 */
    private Integer warnLevel;
    /** 创建时间 */
    private Date createTime;
}
