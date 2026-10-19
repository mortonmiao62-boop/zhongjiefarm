package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.ServiceOrder;
import com.zhongjie.farm.mapper.GrowthRecordMapper;
import com.zhongjie.farm.mapper.LandPlotMapper;
import com.zhongjie.farm.mapper.ServiceOrderMapper;
import com.zhongjie.farm.service.ServiceOrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 服务工单业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class ServiceOrderServiceImpl implements ServiceOrderService {

    /** 服务工单数据访问层 */
    @Resource private ServiceOrderMapper serviceOrderMapper;
    /** 地块数据访问层 */
    @Resource private LandPlotMapper landPlotMapper;
    /** 生长记录数据访问层 */
    @Resource private GrowthRecordMapper growthRecordMapper;

    /**
     * 提交服务工单
     *
     * @param farmerId 农户ID
     * @param plotId 地块ID
     * @param serviceType 服务类型
     * @param remark 备注
     * @return 工单ID
     */
    @Override
    @Transactional
    public Long submit(Long farmerId, Long plotId, String serviceType, String remark) {
        if (farmerId == null || plotId == null) throw BizException.wrongParam("参数不全");
        if (serviceType == null || serviceType.isEmpty()) throw BizException.wrongParam("请选择服务类型");
        LandPlot plot = landPlotMapper.selectById(plotId);
        if (plot == null) throw BizException.notFound("地块");
        if (plot.getFarmerId() == null || !plot.getFarmerId().equals(farmerId))
            throw BizException.wrongParam("只能对自己认养的地块下单");
        ServiceOrder o = new ServiceOrder();
        o.setFarmerId(farmerId);
        o.setPlotId(plotId);
        o.setCropId(plot.getCropId());
        o.setServiceType(serviceType);
        o.setRemark(remark);
        serviceOrderMapper.insertOne(o);
        return o.getOrderId();
    }

    /**
     * 查询农户的服务工单列表
     *
     * @param farmerId 农户ID
     * @return 服务工单列表
     */
    @Override
    public List<ServiceOrder> myOrders(Long farmerId) {
        return serviceOrderMapper.selectByFarmerId(farmerId);
    }

    /**
     * 分页查询服务工单列表
     *
     * @param farmerId 农户ID
     * @param status 工单状态
     * @return 服务工单列表
     */
    @Override
    public List<ServiceOrder> listPage(Long farmerId, Integer status) {
        return serviceOrderMapper.selectPage(farmerId, status);
    }

    /**
     * 处理服务工单
     *
     * @param orderId 工单ID
     * @param status 处理后的状态
     * @param remark 处理备注
     */
    @Override
    @Transactional
    public void process(Long orderId, Integer status, String remark) {
        if (status == null || status < 0 || status > 3) throw BizException.wrongParam("无效状态");
        ServiceOrder o = serviceOrderMapper.selectById(orderId);
        if (o == null) throw BizException.notFound("工单");
        serviceOrderMapper.updateStatus(orderId, status, remark, new Date());
        // 采摘工单完成时，自动生成一条采摘溯源记录
        if (status == 2 && "采摘".equals(o.getServiceType())) {
            GrowthRecord g = new GrowthRecord();
            g.setPlotId(o.getPlotId());
            g.setCropId(o.getCropId());
            g.setStage("采摘");
            g.setRecordTime(new Date());
            g.setDescription(remark != null && !remark.isEmpty() ? remark : "线上采摘工单完成，果实已采收");
            g.setOperator("系统");
            growthRecordMapper.insertOne(g);
        }
    }
}
