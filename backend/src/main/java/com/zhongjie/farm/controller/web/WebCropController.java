package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.CropType;
import com.zhongjie.farm.service.CropTypeService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;

/**
 * 农作物管理接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/crop")
public class WebCropController {

    /** 作物类型业务层 */
    @Resource
    private CropTypeService cropTypeService;

    /**
     * 查询全部作物列表
     *
     * @return 作物类型列表
     */
    @GetMapping("/all")
    public FarmResponse<List<CropType>> all() {
        return FarmResponse.ok(cropTypeService.fetchAll());
    }

    /**
     * 分页查询作物列表
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param cropName 作物名称
     * @return 作物类型列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<CropType>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              @RequestParam(required = false) String cropName) {
        return FarmResponse.ok(cropTypeService.fetchPage(cropName, pageNum, pageSize));
    }

    /**
     * 查询作物详情
     *
     * @param cropId 作物编号
     * @return 作物类型信息
     */
    @GetMapping("/{cropId}")
    public FarmResponse<CropType> detail(@PathVariable Long cropId) {
        return FarmResponse.ok(cropTypeService.fetchById(cropId));
    }

    /**
     * 新增作物
     *
     * @param crop 作物类型对象
     * @return 新增作物的编号
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody CropType crop) {
        Long id = cropTypeService.saveCrop(crop);
        return FarmResponse.okMsg("作物新增成功", id);
    }

    /**
     * 修改作物信息
     *
     * @param crop 作物类型对象
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody CropType crop) {
        cropTypeService.modifyCrop(crop);
        return FarmResponse.okMsg("作物信息已更新");
    }

    /**
     * 删除作物
     *
     * @param cropId 作物编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/remove/{cropId}")
    public FarmResponse<Void> remove(@PathVariable Long cropId) {
        cropTypeService.removeCrop(cropId);
        return FarmResponse.okMsg("作物已删除");
    }
}
