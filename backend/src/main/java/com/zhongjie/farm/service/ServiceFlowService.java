package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.ServiceFlow;
import java.util.List;

/**
 * 服务流程业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface ServiceFlowService {

    /**
     * 查询订单服务流程
     *
     * @param orderId 订单ID
     * @return 服务流程列表
     */
    List<ServiceFlow> flows(Long orderId);

    /**
     * 新增服务流程
     *
     * @param flow 服务流程信息
     * @return 新增后的服务流程ID
     */
    Long add(ServiceFlow flow);

    /**
     * 删除服务流程
     *
     * @param flowId 服务流程ID
     */
    void remove(Long flowId);
}
