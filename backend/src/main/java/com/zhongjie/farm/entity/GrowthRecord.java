package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 溯源生长记录实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class GrowthRecord {
    /** 记录ID */
    private Long recordId;
    /** 地块ID */
    private Long plotId;
    /** 作物ID */
    private Long cropId;
    /** 生长阶段 */
    private String stage;
    /** 记录时间 */
    private Date recordTime;
    /** 描述 */
    private String description;
    /** 图片 */
    private String image;
    /** 操作人 */
    private String operator;
    /** 创建时间 */
    private Date createTime;

    // 联表展示字段（非表列）
    /** 地块编号 */
    private String plotCode;
    /** 作物名称 */
    private String cropName;
}
