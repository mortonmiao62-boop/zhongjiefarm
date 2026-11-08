package com.zhongjie.farm.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 地块实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class LandPlot {
    /** 地块ID */
    private Long plotId;
    /** 地块编号 */
    private String plotCode;
    /** 地块面积(亩) */
    private BigDecimal plotArea;
    /** 农户ID */
    private Long farmerId;
    /** 作物ID */
    private Long cropId;
    private String farmerName;
    private String cropName;
    /** 经度 */
    private BigDecimal plotLng;
    /** 纬度 */
    private BigDecimal plotLat;
    /** 土壤类型 */
    private String soilType;
    /** 地块图片 */
    private String plotImage;
    /** 地块状态(1种植中/0休耕) */
    private Integer plotStatus;
    /** 创建时间 */
    private Date createTime;
}
