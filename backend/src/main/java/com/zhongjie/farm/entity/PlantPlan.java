package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 种植方案实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class PlantPlan {
    /** 方案ID */
    private Long planId;
    /** 地块ID */
    private Long plotId;
    /** 作物ID */
    private Long cropId;
    /** 品质标志(1品质优良) */
    private Integer qualityFlag;
    /** 公开标志(1公开到标杆方案库) */
    private Integer publicFlag;
    /** 方案标题 */
    private String planTitle;
    /** 方案内容 */
    private String planContent;
    /** 创建时间 */
    private Date createTime;

    // 联表展示字段（非表列）
    /** 地块编号 */
    private String plotCode;
    /** 作物名称 */
    private String cropName;
}
