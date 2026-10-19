package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 线下活动实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class Activity {
    /** 活动ID */
    private Long activityId;
    /** 活动标题 */
    private String title;
    /** 活动内容 */
    private String content;
    /** 活动开始时间 */
    private Date activityTime;
    /** 活动结束时间 */
    private Date endTime;
    /** 活动地点 */
    private String location;
    /** 报名名额 */
    private Integer capacity;
    /** 已报名人数 */
    private Integer signupCount;
    /** 活动状态 */
    private Integer activityStatus;
    /** 封面图片 */
    private String coverImage;
    /** 创建时间 */
    private Date createTime;
}
