package com.zhongjie.farm.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 作物类型实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class CropType {
    /** 作物ID */
    private Long cropId;
    /** 作物名称 */
    private String cropName;
    /** 适宜最低温度 */
    private BigDecimal tempMin;
    /** 适宜最高温度 */
    private BigDecimal tempMax;
    /** 适宜最低湿度 */
    private BigDecimal humidityMin;
    /** 适宜最高湿度 */
    private BigDecimal humidityMax;
    /** 适宜最低光照 */
    private Integer lightMin;
    /** 适宜最高光照 */
    private Integer lightMax;
    /** 生长周期(天) */
    private Integer growthDays;
    /** 干旱阈值 */
    private BigDecimal droughtThreshold;
    /** 洪涝阈值 */
    private BigDecimal floodThreshold;
    /** 作物描述 */
    private String cropDesc;
    /** 作物图片 */
    private String cropImage;
    /** 创建时间 */
    private Date createTime;
}
