package com.zhongjie.farm.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.WarnRecord;
import com.zhongjie.farm.mapper.WarnRecordMapper;
import com.zhongjie.farm.service.WarnRecordService;
import com.zhongjie.farm.service.WeatherSchema;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * 预警记录业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class WarnRecordServiceImpl implements WarnRecordService {

    /** 预警记录数据访问层 */
    @Resource private WarnRecordMapper mapper;
    @Resource private WeatherSchema schema;

    /**
     * 根据主键查询预警记录
     *
     * @param id 预警记录ID
     * @return 预警记录信息
     */
    @Override
    public WarnRecord fetchById(Long id) {
        schema.ensure();
        WarnRecord w = mapper.selectById(id);
        if (w == null) throw BizException.notFound("预警记录");
        return w;
    }

    /**
     * 分页查询预警记录
     *
     * @param pid 地块ID
     * @param kind 预警类型
     * @param flag 处理状态
     * @param pn 页码
     * @param ps 每页条数
     * @return 预警记录分页结果
     */
    @Override
    public PageResult<WarnRecord> fetchPage(Long pid, String kind, Integer flag, int pn, int ps) {
        schema.ensure();
        PageHelper.startPage(pn, ps);
        PageInfo<WarnRecord> pi = new PageInfo<>(mapper.selectPage(pid, kind, flag));
        return new PageResult<>(pi.getList(), pi.getTotal());
    }

    /**
     * 查询农户名下地块的预警记录列表
     *
     * @param ids 地块ID集合
     * @return 预警记录列表
     */
    @Override
    public List<WarnRecord> fetchByFarmerPlots(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        schema.ensure();
        return mapper.selectByPlotIds(ids);
    }

    /**
     * 统计未处理的预警记录数量
     *
     * @param ids 地块ID集合
     * @return 未处理预警记录数量
     */
    @Override
    public int countUnhandled(List<Long> ids) {
        if(ids!=null&&!ids.isEmpty())schema.ensure();
        return (ids == null || ids.isEmpty()) ? 0 : mapper.selectUnhandledCount(ids);
    }

    /**
     * 处理预警记录
     *
     * @param id 预警记录ID
     */
    @Override
    public void finishWarn(Long id) {
        schema.ensure();
        if (mapper.selectById(id).getDealFlag() != 0) throw BizException.wrongParam("已处理过");
        mapper.updateDealFlag(id, 1, new Date(), null);
    }

    /**
     * 农户确认预警记录
     *
     * @param id 预警记录ID
     */
    @Override
    public void farmerAck(Long id) { mapper.ackByFarmer(id, 1); }
}
