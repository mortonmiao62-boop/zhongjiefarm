package com.zhongjie.farm.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 预警记录实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class WarnRecord {
    private String environmentSource;
    private Date observedAt;
    /** 预警ID */
    private Long warnId;
    /** 地块ID */
    private Long plotId;
    /** 作物ID */
    private Long cropId;
    /** 气象ID */
    private Long weatherId;
    /** 预警类型 */
    private String warnKind;
    /** 触发阈值 */
    private BigDecimal triggerVal;
    /** 实测值 */
    private BigDecimal realVal;
    /** 预警级别 */
    private Integer warnGrade;
    /** 跟进状态：0待跟进、1已跟进、2待复查、3本次天气提醒解除（不代表作物恢复） */
    private Integer dealFlag;
    /** 农户确认状态 */
    private Integer farmerAck;
    /** 处理时间 */
    private Date dealTime;
    /** 处理备注 */
    private String dealRemark;
    /** 创建时间 */
    private Date createTime;
}
