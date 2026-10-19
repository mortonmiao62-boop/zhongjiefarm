package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 管理员实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class AdminInfo {
    /** 管理员ID */
    private Long adminId;
    /** 管理员姓名 */
    private String adminName;
    /** 登录账号 */
    private String loginAccount;
    /** 登录密码 */
    private String loginPass;
    /** 角色标识 */
    private Integer roleFlag;
    /** 最后登录时间 */
    private Date lastLogin;
    /** 创建时间 */
    private Date createTime;
}
