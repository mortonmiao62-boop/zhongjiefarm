package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.AdoptRequest;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.mapper.AdoptRequestMapper;
import com.zhongjie.farm.mapper.CropTypeMapper;
import com.zhongjie.farm.mapper.FarmerUserMapper;
import com.zhongjie.farm.mapper.LandPlotMapper;
import com.zhongjie.farm.service.AdoptRequestService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 认养申请业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class AdoptRequestServiceImpl implements AdoptRequestService {

    /** 认养申请数据访问层 */
    @Resource private AdoptRequestMapper adoptRequestMapper;
    /** 地块数据访问层 */
    @Resource private LandPlotMapper landPlotMapper;
    /** 作物类型数据访问层 */
    @Resource private CropTypeMapper cropTypeMapper;
    /** 农户用户数据访问层 */
    @Resource private FarmerUserMapper farmerUserMapper;

    /**
     * 查询农户的认养申请列表
     *
     * @param farmerId 农户ID
     * @return 认养申请列表
     */
    @Override
    public List<AdoptRequest> myRequests(Long farmerId) {
        return adoptRequestMapper.selectByFarmerDetail(farmerId);
    }

    /**
     * 查询待处理的认养申请列表
     *
     * @return 认养申请列表
     */
    @Override
    public List<AdoptRequest> pendingList() {
        return adoptRequestMapper.selectPage(null, 0);
    }

    /**
     * 提交认养申请
     *
     * @param farmerId 农户ID
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @return 申请ID
     */
    @Override
    @Transactional
    public Long submit(Long farmerId, Long plotId, Long cropId) {
        LandPlot plot = landPlotMapper.selectById(plotId);
        if (plot == null) throw BizException.notFound("地块");
        if (plot.getFarmerId() != null && plot.getFarmerId() > 0)
            throw BizException.wrongParam("该地块已被认养");
        if (cropTypeMapper.selectById(cropId) == null)
            throw BizException.notFound("作物");
        AdoptRequest req = new AdoptRequest();
        req.setFarmerId(farmerId); req.setPlotId(plotId); req.setCropId(cropId);
        adoptRequestMapper.insertOne(req);
        return req.getRequestId();
    }

    /**
     * 审核通过认养申请
     *
     * @param requestId 申请ID
     */
    @Override
    @Transactional
    public void approve(Long requestId) {
        AdoptRequest req = adoptRequestMapper.selectById(requestId);
        if (req == null) throw BizException.notFound("申请");
        if (req.getReqStatus() != 0) throw BizException.wrongParam("该申请已处理");
        // 更新地块归属和作物
        LandPlot plot = landPlotMapper.selectById(req.getPlotId());
        plot.setFarmerId(req.getFarmerId()); plot.setCropId(req.getCropId());
        landPlotMapper.updateById(plot);
        // 更新农户地块计数
        int cnt = landPlotMapper.countByFarmerId(req.getFarmerId());
        farmerUserMapper.updatePlotCount(req.getFarmerId(), cnt);
        adoptRequestMapper.updateStatus(requestId, 1, null, new Date());
    }

    /**
     * 驳回认养申请
     *
     * @param requestId 申请ID
     * @param remark 驳回原因
     */
    @Override
    public void reject(Long requestId, String remark) {
        AdoptRequest req = adoptRequestMapper.selectById(requestId);
        if (req == null) throw BizException.notFound("申请");
        if (req.getReqStatus() != 0) throw BizException.wrongParam("该申请已处理");
        adoptRequestMapper.updateStatus(requestId, 2, remark, new Date());
    }
}
