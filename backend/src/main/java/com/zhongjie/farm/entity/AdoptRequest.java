package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 认养申请实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class AdoptRequest {
    /** 申请ID */
    private Long requestId;
    /** 农户ID */
    private Long farmerId;
    /** 地块ID */
    private Long plotId;
    /** 作物ID */
    private Long cropId;
    /** 申请状态 */
    private Integer reqStatus;
    /** 申请时间 */
    private Date reqTime;
    /** 处理时间 */
    private Date dealTime;
    /** 处理备注 */
    private String dealRemark;
    // 展示字段（关联查询填充，非表字段）
    /** 地块编号 */
    private String plotCode;
    /** 作物名称 */
    private String cropName;
}
