package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.WarnRecord;
import com.zhongjie.farm.mapper.WarnRecordMapper;
import com.zhongjie.farm.service.WarnRecordService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 预警记录接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/warn")
public class WebWarnController {

    /** 预警记录业务层 */
    @Resource private WarnRecordService warnRecordService;
    /** 预警记录数据访问层 */
    @Resource private WarnRecordMapper warnRecordMapper;

    /**
     * 分页查询预警记录
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param plotId 地块编号
     * @param warnKind 预警类型
     * @param dealFlag 处理状态
     * @return 预警记录分页列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<WarnRecord>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) Long plotId,
                                                @RequestParam(required = false) String warnKind,
                                                @RequestParam(required = false) Integer dealFlag) {
        PageResult<WarnRecord> pr = warnRecordService.fetchPage(plotId, warnKind, dealFlag, pageNum, pageSize);
        return FarmResponse.okPage(pr.getList(), pr.getTotal());
    }

    /**
     * 查询预警详情
     *
     * @param warnId 预警记录编号
     * @return 预警记录信息
     */
    @AdminOnly
    @GetMapping("/{warnId}")
    public FarmResponse<WarnRecord> detail(@PathVariable Long warnId) {
        return FarmResponse.ok(warnRecordService.fetchById(warnId));
    }

    /**
     * 处理预警
     *
     * @param warnId 预警记录编号
     * @param body 请求体，包含处理备注
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/deal/{warnId}")
    public FarmResponse<Void> deal(@PathVariable Long warnId, @RequestBody Map<String,String> body) {
        String r = body != null ? body.getOrDefault("remark", "") : "";
        warnRecordMapper.updateDealFlag(warnId, 1, new Date(), r);
        return FarmResponse.okMsg("已处理");
    }
}
