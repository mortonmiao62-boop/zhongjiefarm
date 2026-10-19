package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.ServiceFlow;
import com.zhongjie.farm.entity.ServiceOrder;
import com.zhongjie.farm.service.ServiceFlowService;
import com.zhongjie.farm.service.ServiceOrderService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * 农事工单接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/order")
public class WebOrderController {

    /** 服务工单业务层 */
    @Resource private ServiceOrderService serviceOrderService;
    /** 服务流程业务层 */
    @Resource private ServiceFlowService serviceFlowService;

    /**
     * 查询农户名下工单
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 服务工单列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<ServiceOrder>> my(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(serviceOrderService.myOrders(farmerId));
    }

    /**
     * 分页查询工单列表
     *
     * @param farmerId 农户编号
     * @param status 工单状态
     * @return 服务工单列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<ServiceOrder>> page(@RequestParam(required = false) Long farmerId,
                                                 @RequestParam(required = false) Integer status) {
        return FarmResponse.ok(serviceOrderService.listPage(farmerId, status));
    }

    /**
     * 提交服务工单
     *
     * @param body 请求体，包含地块编号、服务类型及备注
     * @param session 会话对象
     * @return 新增工单的编号
     */
    @FarmerOnly
    @PostMapping("/submit")
    public FarmResponse<Long> submit(@RequestBody Map<String, Object> body, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        Long id = serviceOrderService.submit(fid, toLong(body.get("plotId")), (String) body.get("serviceType"), (String) body.get("remark"));
        return FarmResponse.okMsg("下单成功，等待管理员处理", id);
    }

    /**
     * 处理工单
     *
     * @param id 工单编号
     * @param body 请求体，包含处理状态及备注
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/process/{id}")
    public FarmResponse<Void> process(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        serviceOrderService.process(id, toInt(body.get("status")), (String) body.get("remark"));
        return FarmResponse.okMsg("已更新工单状态");
    }

    /**
     * 查询工单流程记录
     *
     * @param orderId 工单编号
     * @return 服务流程列表
     */
    @GetMapping("/flow/{orderId}")
    public FarmResponse<List<ServiceFlow>> flows(@PathVariable Long orderId) {
        return FarmResponse.ok(serviceFlowService.flows(orderId));
    }

    /**
     * 新增流程记录
     *
     * @param body 请求体，包含流程记录字段
     * @return 新增流程记录的编号
     */
    @AdminOnly
    @PostMapping("/flow")
    public FarmResponse<Long> addFlow(@RequestBody Map<String, Object> body) {
        ServiceFlow f = new ServiceFlow();
        f.setOrderId(toLong(body.get("orderId")));
        f.setStepName((String) body.get("stepName"));
        f.setDescription((String) body.get("description"));
        f.setImage((String) body.get("image"));
        f.setVideo((String) body.get("video"));
        f.setOperator((String) body.get("operator"));
        return FarmResponse.okMsg("已记录服务步骤", serviceFlowService.add(f));
    }

    /**
     * 删除流程记录
     *
     * @param flowId 流程记录编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/flow/{flowId}")
    public FarmResponse<Void> removeFlow(@PathVariable Long flowId) {
        serviceFlowService.remove(flowId);
        return FarmResponse.okMsg("已删除该步骤");
    }

    /**
     * 对象转换为长整型
     *
     * @param o 待转换对象
     * @return 转换后的长整型值
     */
    private Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        return Long.valueOf(o.toString());
    }

    /**
     * 对象转换为整型
     *
     * @param o 待转换对象
     * @return 转换后的整型值
     */
    private Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        return Integer.valueOf(o.toString());
    }
}
