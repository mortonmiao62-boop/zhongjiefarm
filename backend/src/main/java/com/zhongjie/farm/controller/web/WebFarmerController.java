package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.FarmerUser;
import com.zhongjie.farm.service.FarmerUserService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;

/**
 * 农户管理接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/farmer")
public class WebFarmerController {

    /** 农户业务层 */
    @Resource
    private FarmerUserService farmerUserService;

    /**
     * 分页查询农户列表
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param farmerName 农户姓名
     * @param farmerStatus 农户状态
     * @return 农户分页列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<FarmerUser>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) String farmerName,
                                                @RequestParam(required = false) Integer farmerStatus) {
        PageResult<FarmerUser> pr = farmerUserService.fetchPage(farmerName, farmerStatus, pageNum, pageSize);
        return FarmResponse.okPage(pr.getList(), pr.getTotal());
    }

    /**
     * 查询农户详情
     *
     * @param farmerId 农户编号
     * @return 农户信息
     */
    @AdminOnly
    @GetMapping("/{farmerId}")
    public FarmResponse<FarmerUser> detail(@PathVariable Long farmerId) {
        return FarmResponse.ok(farmerUserService.fetchById(farmerId));
    }

    /**
     * 新增农户
     *
     * @param farmer 农户对象
     * @return 新增农户的编号
     */
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody FarmerUser farmer) {
        Long id = farmerUserService.saveFarmer(farmer);
        return FarmResponse.okMsg("农户新增成功", id);
    }

    /**
     * 修改农户信息
     *
     * @param farmer 农户对象
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody FarmerUser farmer) {
        farmerUserService.modifyFarmer(farmer);
        return FarmResponse.okMsg("农户信息已更新");
    }

    /**
     * 停用农户
     *
     * @param farmerId 农户编号
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/remove/{farmerId}")
    public FarmResponse<Void> remove(@PathVariable Long farmerId) {
        farmerUserService.removeFarmer(farmerId);
        return FarmResponse.okMsg("农户已停用");
    }
}
