package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.FarmerUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 农户用户数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface FarmerUserMapper {
    /**
     * 根据手机号查询农户用户
     *
     * @param phone 手机号
     * @return 农户用户
     */
    FarmerUser selectByPhone(@Param("phone") String phone);
    /**
     * 根据农户ID查询农户用户
     *
     * @param farmerId 农户ID
     * @return 农户用户
     */
    FarmerUser selectById(@Param("farmerId") Long farmerId);
    /**
     * 根据农户名称和状态分页条件查询农户用户
     *
     * @param farmerName 农户名称
     * @param farmerStatus 农户状态
     * @return 农户用户列表
     */
    List<FarmerUser> selectPage(@Param("farmerName") String farmerName,
                                @Param("farmerStatus") Integer farmerStatus);
    /**
     * 新增单条农户用户
     *
     * @param farmer 农户用户
     * @return 影响行数
     */
    int insertOne(FarmerUser farmer);
    /**
     * 根据农户ID更新农户用户
     *
     * @param farmer 农户用户
     * @return 影响行数
     */
    int updateById(FarmerUser farmer);
    /**
     * 更新农户名下土地数量
     *
     * @param farmerId 农户ID
     * @param count 土地数量
     * @return 影响行数
     */
    int updatePlotCount(@Param("farmerId") Long farmerId, @Param("count") Integer count);
    /**
     * 更新农户状态
     *
     * @param farmerId 农户ID
     * @param status 农户状态
     * @return 影响行数
     */
    int updateStatus(@Param("farmerId") Long farmerId, @Param("status") Integer status);
}
