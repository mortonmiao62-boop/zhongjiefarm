package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.ServiceFlow;
import com.zhongjie.farm.mapper.ServiceFlowMapper;
import com.zhongjie.farm.service.ServiceFlowService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 服务进度业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class ServiceFlowServiceImpl implements ServiceFlowService {

    /** 服务进度数据访问层 */
    @Resource private ServiceFlowMapper serviceFlowMapper;

    /**
     * 查询工单的服务进度列表
     *
     * @param orderId 工单ID
     * @return 服务进度列表
     */
    @Override
    public List<ServiceFlow> flows(Long orderId) {
        return serviceFlowMapper.selectByOrderId(orderId);
    }

    /**
     * 新增服务进度记录
     *
     * @param flow 服务进度信息
     * @return 新增后的服务进度ID
     */
    @Override
    public Long add(ServiceFlow flow) {
        if (flow == null || flow.getOrderId() == null) throw BizException.wrongParam("缺少工单ID");
        if (flow.getStepName() == null || flow.getStepName().isEmpty()) throw BizException.wrongParam("请填写步骤名称");
        if (flow.getFlowTime() == null) flow.setFlowTime(new Date());
        serviceFlowMapper.insertOne(flow);
        return flow.getFlowId();
    }

    /**
     * 删除服务进度记录
     *
     * @param flowId 服务进度ID
     */
    @Override
    public void remove(Long flowId) {
        serviceFlowMapper.deleteById(flowId);
    }
}
