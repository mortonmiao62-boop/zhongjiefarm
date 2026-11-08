package com.zhongjie.farm.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import com.zhongjie.farm.service.LandPlotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.List;

/**
 * 地块业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class LandPlotServiceImpl implements LandPlotService {

    /** 地块数据访问层 */
    @org.springframework.beans.factory.annotation.Value("${ai.showcase.phone:${SHOWCASE_PHONE:}}") private String showcasePhone;
    @Resource private LandPlotMapper landPlotMapper;
    /** 农户用户数据访问层 */
    @Resource private FarmerUserMapper farmerUserMapper;
    /** 作物类型数据访问层 */
    @Resource private CropTypeMapper cropTypeMapper;
    @Resource private org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** 地块面积上限 */
    private static final BigDecimal AREA_CAP = new BigDecimal("10000");

    /**
     * 根据主键查询地块信息
     *
     * @param plotId 地块ID
     * @return 地块信息
     */
    @Override
    public LandPlot fetchById(Long plotId) {
        LandPlot p = landPlotMapper.selectById(plotId);
        if (p == null) throw BizException.notFound("地块");
        return p;
    }

    /**
     * 查询指定农户名下的地块列表
     *
     * @param farmerId 农户ID
     * @return 地块列表
     */
    @Override
    public List<LandPlot> fetchByFarmerId(Long farmerId) {
        return landPlotMapper.selectByFarmerId(farmerId);
    }

    /**
     * 分页查询地块列表
     *
     * @param code 地块编号
     * @param fid 农户ID
     * @param page 页码
     * @param size 每页条数
     * @return 地块分页结果
     */
    @Override
    public PageResult<LandPlot> fetchPage(String code, Long fid, int page, int size, boolean showcaseOnly) {
        PageHelper.startPage(page, size);
        PageInfo<LandPlot> pi = new PageInfo<>(landPlotMapper.selectPage(code, fid, showcaseOnly, showcasePhone));
        return new PageResult<>(pi.getList(), pi.getTotal());
    }

    /**
     * 新增地块
     *
     * @param plot 地块信息
     * @return 新增后的地块ID
     */
    @Override
    @Transactional
    public Long saveLandPlot(LandPlot plot) {
        // 校验面积
        if (plot.getPlotArea().compareTo(BigDecimal.ZERO) <= 0) throw BizException.wrongParam("地块面积须大于0");
        if (plot.getPlotArea().compareTo(AREA_CAP) > 0) throw BizException.wrongParam("面积超标");

        if (plot.getFarmerId() != null && plot.getFarmerId() > 0) {
            FarmerUser f = farmerUserMapper.selectById(plot.getFarmerId());
            if (f == null) throw BizException.notFound("用户");
        }

        // Names may repeat across accounts; one farmer still needs distinguishable labels.
        if(plot.getFarmerId()!=null && landPlotMapper.selectByFarmerId(plot.getFarmerId()).stream().anyMatch(p->java.util.Objects.equals(p.getPlotCode(),plot.getPlotCode())))
            throw BizException.alreadyExists("本人同名田块，请换一个便于区分的名称");

        if (plot.getCropId() != null && cropTypeMapper.selectById(plot.getCropId()) == null)
            throw BizException.notFound("作物");

        if (plot.getPlotStatus() == null) plot.setPlotStatus(plot.getCropId() == null ? 0 : 1);
        landPlotMapper.insertOne(plot);
        if (plot.getFarmerId() != null && plot.getFarmerId() > 0)
            farmerUserMapper.updatePlotCount(plot.getFarmerId(), landPlotMapper.countByFarmerId(plot.getFarmerId()));
        return plot.getPlotId();
    }

    /**
     * 修改地块信息
     *
     * @param plot 地块信息
     */
    @Override
    public void modifyLandPlot(LandPlot plot) {
        LandPlot old = fetchById(plot.getPlotId());
        if (plot.getPlotArea() != null) {
            if (plot.getPlotArea().compareTo(BigDecimal.ZERO) <= 0) throw BizException.wrongParam("面积无效");
        }
        if (plot.getCropId() != null) {
            if (cropTypeMapper.selectById(plot.getCropId()) == null) throw BizException.notFound("作物");
        }
        if (plot.getFarmerId() != null && !plot.getFarmerId().equals(old.getFarmerId())) {
            if (farmerUserMapper.selectById(plot.getFarmerId()) == null) throw BizException.notFound("新农户");
            farmerUserMapper.updatePlotCount(old.getFarmerId(), Math.max(0, landPlotMapper.countByFarmerId(old.getFarmerId()) - 1));
            farmerUserMapper.updatePlotCount(plot.getFarmerId(), landPlotMapper.countByFarmerId(plot.getFarmerId()) + 1);
        }
        landPlotMapper.updateById(plot);
    }

    /**
     * 删除地块
     *
     * @param plotId 地块ID
     */
    @Override
    @Transactional
    public void removeLandPlot(Long plotId) {
        LandPlot p = fetchById(plotId);
        // Delete linked database rows in dependency order; never leave inaccessible orphans.
        if(hasTable("ai_agent_run")) {
            java.util.List<java.util.Map<String,Object>> histories=jdbc.queryForList("SELECT id,payload,status FROM ai_agent_run");
            java.util.List<String> ids=new java.util.ArrayList<>();
            com.fasterxml.jackson.databind.ObjectMapper json=new com.fasterxml.jackson.databind.ObjectMapper();
            for(java.util.Map<String,Object> history:histories) {
                try {
                    if(json.readTree(String.valueOf(history.get("payload"))).path("plotId").asLong(-1)!=plotId)continue;
                    if(java.util.Arrays.asList("queued","running").contains(history.get("status")))throw new com.zhongjie.farm.common.BizException(409,"该田块仍在分析，请先停止分析再删除");
                    ids.add(String.valueOf(history.get("id")));
                } catch(java.io.IOException malformed) {throw new com.zhongjie.farm.common.BizException(409,"存在无法核对的历史分析，请先修复记录后再删除田块");}
            }
            for(String id:ids)jdbc.update("DELETE FROM ai_agent_run WHERE id=?",id);
        }
        if(hasTable("admin_warn_followup")&&hasTable("warn_record"))jdbc.update("DELETE FROM admin_warn_followup WHERE warn_id IN (SELECT warn_id FROM warn_record WHERE plot_id=?)",plotId);
        if(hasTable("service_flow")&&hasTable("service_order"))jdbc.update("DELETE FROM service_flow WHERE order_id IN (SELECT order_id FROM service_order WHERE plot_id=?)",plotId);
        for(String table:java.util.Arrays.asList("adopt_request","plant_plan","service_order","growth_record","warn_record","sim_weather"))
            if(hasTable(table))jdbc.update("DELETE FROM "+table+" WHERE plot_id=?",plotId);
        landPlotMapper.deleteById(plotId);
        if(p.getFarmerId()!=null&&p.getFarmerId()>0)farmerUserMapper.updatePlotCount(p.getFarmerId(), Math.max(0, landPlotMapper.countByFarmerId(p.getFarmerId())));
    }
    private boolean hasTable(String table) {
        return Boolean.TRUE.equals(jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Boolean>)connection->{
            for(String name:java.util.Arrays.asList(table,table.toUpperCase(java.util.Locale.ROOT)))
                try(java.sql.ResultSet rows=connection.getMetaData().getTables(connection.getCatalog(),null,name,new String[]{"TABLE"})){if(rows.next())return true;}
            return false;
        }));
    }
}
