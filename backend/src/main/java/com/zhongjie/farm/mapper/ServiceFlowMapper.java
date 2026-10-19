package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.ServiceFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 服务流程数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ServiceFlowMapper {
    /**
     * 新增单条服务流程
     *
     * @param flow 服务流程
     * @return 影响行数
     */
    int insertOne(ServiceFlow flow);
    /**
     * 查询指定订单的服务流程列表
     *
     * @param orderId 订单ID
     * @return 服务流程列表
     */
    List<ServiceFlow> selectByOrderId(@Param("orderId") Long orderId);
    /**
     * 根据流程ID删除服务流程
     *
     * @param flowId 流程ID
     * @return 影响行数
     */
    int deleteById(@Param("flowId") Long flowId);
}
