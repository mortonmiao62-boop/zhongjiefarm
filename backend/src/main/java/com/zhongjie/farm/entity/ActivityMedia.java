package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 活动影像实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class ActivityMedia {
    /** 影像ID */
    private Long mediaId;
    /** 活动ID */
    private Long activityId;
    /** 媒体类型(0图片/1视频) */
    private Integer mediaType;
    /** 媒体地址 */
    private String mediaUrl;
    /** 说明文字 */
    private String caption;
    /** 创建时间 */
    private Date createTime;
}
