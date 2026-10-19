package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.ServiceOrder;
import java.util.List;

/**
 * 服务订单业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface ServiceOrderService {

    /**
     * 提交服务订单
     *
     * @param farmerId 农户ID
     * @param plotId 地块ID
     * @param serviceType 服务类型
     * @param remark 备注
     * @return 订单ID
     */
    Long submit(Long farmerId, Long plotId, String serviceType, String remark);

    /**
     * 查询我的服务订单
     *
     * @param farmerId 农户ID
     * @return 服务订单列表
     */
    List<ServiceOrder> myOrders(Long farmerId);

    /**
     * 分页条件查询服务订单
     *
     * @param farmerId 农户ID
     * @param status 订单状态
     * @return 服务订单列表
     */
    List<ServiceOrder> listPage(Long farmerId, Integer status);

    /**
     * 处理服务订单
     *
     * @param orderId 订单ID
     * @param status 订单状态
     * @param remark 处理备注
     */
    void process(Long orderId, Integer status, String remark);
}
