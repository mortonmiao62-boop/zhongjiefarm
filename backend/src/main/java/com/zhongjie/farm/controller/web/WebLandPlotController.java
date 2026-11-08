package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.service.LandPlotService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 地块管理接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/plot")
public class WebLandPlotController {

    /** 地块业务层 */
    @Resource
    private LandPlotService landPlotService;
    @Resource private com.zhongjie.farm.service.PlaceSearchService places;
    @org.springframework.beans.factory.annotation.Value("${ai.map.web-key:}") private String mapKey;
    @org.springframework.beans.factory.annotation.Value("${ai.map.security-code:}") private String mapSecurityCode;
    @AdminOnly @GetMapping("/locations")
    public FarmResponse<java.util.List<java.util.Map<String,Object>>> locations(@RequestParam String q) {return FarmResponse.ok(places.search(q));}
    @AdminOnly @GetMapping("/map-config")
    public FarmResponse<java.util.Map<String,String>> mapConfig() {
        java.util.Map<String,String> config=new java.util.LinkedHashMap<>();config.put("key",mapKey);config.put("securityCode",mapSecurityCode);return FarmResponse.ok(config);
    }

    /**
     * 分页查询地块列表
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param plotCode 地块编码
     * @param farmerId 农户编号
     * @return 地块分页列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<LandPlot>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              @RequestParam(required = false) String plotCode,
                                              @RequestParam(required = false) Long farmerId,
                                              @RequestParam(defaultValue = "false") boolean showcaseOnly) {
        PageResult<LandPlot> pr = landPlotService.fetchPage(plotCode, farmerId, pageNum, pageSize, showcaseOnly);
        return FarmResponse.okPage(pr.getList(), pr.getTotal());
    }

    /**
     * 查询地块详情
     *
     * @param plotId 地块编号
     * @return 地块信息
     */
    @AdminOnly
    @GetMapping("/{plotId}")
    public FarmResponse<LandPlot> detail(@PathVariable Long plotId) {
        return FarmResponse.ok(landPlotService.fetchById(plotId));
    }

    /**
     * 查询农户名下的地块
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 地块列表
     */
    @FarmerOnly
    @GetMapping("/field/{farmerId}")
    public FarmResponse<List<LandPlot>> plotsByFarmer(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(landPlotService.fetchByFarmerId(farmerId));
    }

    /**
     * 录入地块
     *
     * @param plot 地块对象
     * @return 新增地块的编号
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody LandPlot plot) {
        throw com.zhongjie.farm.common.BizException.wrongParam("请由用户在农事记录中登记田块，后台不新增或分配田块");
    }

    /**
     * 修改地块信息
     *
     * @param plot 地块对象
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody LandPlot plot) {
        if(plot==null||plot.getPlotId()==null)throw com.zhongjie.farm.common.BizException.wrongParam("缺少田块编号");
        LandPlot old=landPlotService.fetchById(plot.getPlotId());
        if(plot.getFarmerId()!=null&&!java.util.Objects.equals(old.getFarmerId(),plot.getFarmerId()) || plot.getCropId()!=null&&!java.util.Objects.equals(old.getCropId(),plot.getCropId()))
            throw com.zhongjie.farm.common.BizException.wrongParam("田块归属和种植作物请由用户登记，管理员只能核对位置资料");
        if((plot.getPlotLng()==null)!=(plot.getPlotLat()==null) || plot.getPlotLng()!=null&&(plot.getPlotLng().abs().compareTo(new java.math.BigDecimal("180"))>0||plot.getPlotLat().abs().compareTo(new java.math.BigDecimal("90"))>0))
            throw com.zhongjie.farm.common.BizException.wrongParam("请填写有效的一组经纬度");
        plot.setFarmerId(old.getFarmerId());plot.setCropId(old.getCropId());plot.setPlotStatus(old.getPlotStatus());plot.setPlotCode(old.getPlotCode());plot.setPlotArea(old.getPlotArea());
        landPlotService.modifyLandPlot(plot);
        return FarmResponse.okMsg("地块信息已更新");
    }

    /**
     * 删除地块
     *
     * @param plotId 地块编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/remove/{plotId}")
    public FarmResponse<Void> remove(@PathVariable Long plotId) {
        landPlotService.removeLandPlot(plotId);
        return FarmResponse.okMsg("地块已删除");
    }
}
