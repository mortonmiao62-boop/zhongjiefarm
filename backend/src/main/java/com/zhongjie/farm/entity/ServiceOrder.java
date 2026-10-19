package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 农事工单实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class ServiceOrder {
    /** 工单ID */
    private Long orderId;
    /** 地块ID */
    private Long plotId;
    /** 农户ID */
    private Long farmerId;
    /** 作物ID */
    private Long cropId;
    /** 农事服务类型 */
    private String serviceType;
    /** 工单状态 */
    private Integer orderStatus;
    /** 备注 */
    private String remark;
    /** 创建时间 */
    private Date createTime;
    /** 处理时间 */
    private Date dealTime;
    /** 处理备注 */
    private String dealRemark;

    // 联表展示字段（非表列）
    /** 地块编号 */
    private String plotCode;
    /** 作物名称 */
    private String cropName;
}
