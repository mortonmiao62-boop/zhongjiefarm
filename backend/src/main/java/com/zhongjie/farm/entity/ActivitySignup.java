package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 活动报名实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class ActivitySignup {
    /** 报名ID */
    private Long signupId;
    /** 活动ID */
    private Long activityId;
    /** 农户ID */
    private Long farmerId;
    /** 报名时间 */
    private Date signupTime;
    /** 报名状态 */
    private Integer signupStatus;

    // 联表展示字段（非表列）
    /** 农户姓名 */
    private String farmerName;
    /** 联系电话 */
    private String phone;
    /** 活动标题 */
    private String activityTitle;
}
