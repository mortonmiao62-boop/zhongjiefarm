package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 工单流程实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class ServiceFlow {
    /** 流程ID */
    private Long flowId;
    /** 工单ID */
    private Long orderId;
    /** 步骤名称 */
    private String stepName;
    /** 流程时间 */
    private Date flowTime;
    /** 描述 */
    private String description;
    /** 图片 */
    private String image;
    /** 视频 */
    private String video;
    /** 操作人 */
    private String operator;
}
