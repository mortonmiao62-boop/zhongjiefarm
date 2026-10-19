package com.zhongjie.farm.service;

import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.FarmerUser;

/**
 * 农户用户业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface FarmerUserService {

    /**
     * 通过手机号登录
     *
     * @param phone 手机号
     * @param password 密码
     * @return 农户用户信息
     */
    FarmerUser loginByPhone(String phone, String password);

    /**
     * 根据ID查询农户
     *
     * @param farmerId 农户ID
     * @return 农户用户信息
     */
    FarmerUser fetchById(Long farmerId);

    /**
     * 分页条件查询农户
     *
     * @param farmerName 农户姓名
     * @param farmerStatus 农户状态
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 农户用户分页结果
     */
    PageResult<FarmerUser> fetchPage(String farmerName, Integer farmerStatus, int pageNum, int pageSize);

    /**
     * 新增农户
     *
     * @param farmer 农户用户信息
     * @return 新增后的农户ID
     */
    Long saveFarmer(FarmerUser farmer);

    /**
     * 修改农户信息
     *
     * @param farmer 农户用户信息
     */
    void modifyFarmer(FarmerUser farmer);

    /**
     * 删除农户
     *
     * @param farmerId 农户ID
     */
    void removeFarmer(Long farmerId);

    /**
     * 增减农户地块数量
     *
     * @param farmerId 农户ID
     * @param delta 增减数量
     */
    void incrPlotCount(Long farmerId, int delta);

    /**
     * 重置密码
     *
     * @param phone 手机号
     * @param newPassword 新密码
     */
    void resetPassword(String phone, String newPassword);

    /**
     * 修改密码
     *
     * @param farmerId 农户ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    void changePassword(Long farmerId, String oldPassword, String newPassword);
}
