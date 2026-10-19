package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.AdoptRequest;
import com.zhongjie.farm.service.AdoptRequestService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 认养审批接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/adopt")
public class WebAdoptController {

    /** 认养申请业务层 */
    @Resource private AdoptRequestService adoptRequestService;

    /**
     * 查询待审批认养申请列表
     *
     * @return 待审批认养申请列表
     */
    @AdminOnly
    @GetMapping("/pending")
    public FarmResponse<List<AdoptRequest>> pending() {
        return FarmResponse.ok(adoptRequestService.pendingList());
    }

    /**
     * 审批通过认养申请
     *
     * @param id 认养申请编号
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/approve/{id}")
    public FarmResponse<Void> approve(@PathVariable Long id) {
        adoptRequestService.approve(id);
        return FarmResponse.okMsg("审批通过，地块已绑定");
    }

    /**
     * 审批拒绝认养申请
     *
     * @param id 认养申请编号
     * @param body 请求体，包含拒绝原因
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/reject/{id}")
    public FarmResponse<Void> reject(@PathVariable Long id, @RequestBody Map<String,String> body) {
        adoptRequestService.reject(id, body != null ? body.get("remark") : null);
        return FarmResponse.okMsg("已拒绝");
    }
}
