package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.AdminInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 管理员信息数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface AdminInfoMapper {
    /**
     * 根据登录账号查询管理员信息
     *
     * @param loginAccount 登录账号
     * @return 管理员信息
     */
    AdminInfo selectByAccount(@Param("loginAccount") String loginAccount);
    /**
     * 根据管理员ID查询管理员信息
     *
     * @param adminId 管理员ID
     * @return 管理员信息
     */
    AdminInfo selectById(@Param("adminId") Long adminId);
}
