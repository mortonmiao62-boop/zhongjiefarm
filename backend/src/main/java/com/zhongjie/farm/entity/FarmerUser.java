package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 农户实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class FarmerUser {
    /** Runtime presentation flag; not persisted. */
    private Boolean showcase;
    /** 农户ID */
    private Long farmerId;
    /** 农户姓名 */
    private String farmerName;
    /** 联系电话 */
    private String phone;
    /** 登录编号 */
    private String loginCode;
    /** 登录密码 */
    private String loginPass;
    /** 所属村庄 */
    private String village;
    /** 地块数量 */
    private Integer plotCount;
    /** 农户状态 */
    private Integer farmerStatus;
    /** 创建时间 */
    private Date createTime;
}
