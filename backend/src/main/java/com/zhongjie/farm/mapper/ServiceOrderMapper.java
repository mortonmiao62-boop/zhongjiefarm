package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.ServiceOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Date;
import java.util.List;

/**
 * 服务订单数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ServiceOrderMapper {
    /**
     * 新增单条服务订单
     *
     * @param order 服务订单
     * @return 影响行数
     */
    int insertOne(ServiceOrder order);
    /**
     * 根据订单ID查询单条服务订单
     *
     * @param orderId 订单ID
     * @return 服务订单
     */
    ServiceOrder selectById(@Param("orderId") Long orderId);
    /**
     * 查询指定农户的服务订单列表
     *
     * @param farmerId 农户ID
     * @return 服务订单列表
     */
    List<ServiceOrder> selectByFarmerId(@Param("farmerId") Long farmerId);
    /**
     * 根据农户ID和订单状态分页条件查询服务订单
     *
     * @param farmerId 农户ID
     * @param status 订单状态
     * @return 服务订单列表
     */
    List<ServiceOrder> selectPage(@Param("farmerId") Long farmerId,
                                  @Param("status") Integer status);
    /**
     * 更新服务订单状态
     *
     * @param orderId 订单ID
     * @param status 订单状态
     * @param remark 处理备注
     * @param dealTime 处理时间
     * @return 影响行数
     */
    int updateStatus(@Param("orderId") Long orderId,
                     @Param("status") Integer status,
                     @Param("remark") String remark,
                     @Param("dealTime") Date dealTime);
}
