package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import java.util.*;

/** A parameterized field scope shared by scene, counts, reminders and observations. */
final class AdminScreenScope {
    final String crop, query, sql;
    private final List<Object> parameters=new ArrayList<>();

    AdminScreenScope(String crop,String query) {
        this.crop=crop==null?"all":crop;
        this.query=query==null?"":query.trim();
        if (this.query.length()>60) throw BizException.wrongParam("田块搜索不能超过60字");
        String clause="1=1";
        switch (this.crop) {
            case "all": break;
            case "tomato": clause="p.plot_status=1 AND c.crop_name IN ('番茄','西红柿')"; break;
            case "wheat": clause="p.plot_status=1 AND c.crop_name IN ('小麦','冬小麦','春小麦')"; break;
            case "corn": clause="p.plot_status=1 AND c.crop_name IN ('玉米','夏玉米','春玉米')"; break;
            case "fallow": clause="p.plot_status=0"; break;
            default: throw BizException.wrongParam("作物筛选无效");
        }
        if (!this.query.isEmpty()) {
            clause+=" AND p.plot_code LIKE ? ESCAPE '!'";
            parameters.add("%"+this.query.replace("!","!!").replace("%","!%").replace("_","!_")+"%");
        }
        sql=clause+" AND p.farmer_id IN (SELECT farmer_id FROM farmer_user) AND p.plot_id NOT IN (SELECT hidden.plot_id FROM land_plot hidden WHERE hidden.plot_id=5 AND hidden.plot_code='LP-WF-005')";
    }

    Object[] args(Object... leading) {
        List<Object> all=new ArrayList<>(Arrays.asList(leading));all.addAll(parameters);return all.toArray();
    }
}
