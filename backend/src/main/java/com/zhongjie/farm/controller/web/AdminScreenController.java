package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.service.AdminScreenService;
import com.zhongjie.farm.service.AdminFieldDetailService;
import com.zhongjie.farm.service.AdminAlertService;
import com.zhongjie.farm.entity.AdminInfo;
import com.zhongjie.farm.common.BizException;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.util.Map;

@RestController
@AdminOnly
@RequestMapping("/web/admin")
public class AdminScreenController {
    @Resource private AdminScreenService screen;
    @Resource private AdminFieldDetailService fields;
    @Resource private AdminAlertService followUps;
    @GetMapping("/screen")
    public FarmResponse<Map<String,Object>> snapshot(@RequestParam(defaultValue="all") String crop,
            @RequestParam(defaultValue="") String q,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");
        return FarmResponse.ok(screen.snapshot(crop,q));
    }

    @GetMapping("/fields/{id}")
    public FarmResponse<Map<String,Object>> field(@PathVariable long id,HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return FarmResponse.ok(fields.detail(id));
    }

    @GetMapping("/alerts/{id}/followups")
    public FarmResponse<Map<String,Object>> history(@PathVariable long id,HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return FarmResponse.ok(followUps.history(id));
    }

    @PostMapping(value="/alerts/{id}/followups",consumes="application/json")
    public FarmResponse<Map<String,Object>> update(@PathVariable long id,@RequestBody AdminAlertService.Update input,
            HttpSession session,HttpServletResponse response) {
        Object identity=session.getAttribute("webAdmin");
        if (!(identity instanceof AdminInfo)) throw new BizException(401,"请重新登录管理员账号");
        response.setHeader("Cache-Control","no-store");
        return FarmResponse.ok(followUps.update(id,input,(AdminInfo)identity));
    }
}
