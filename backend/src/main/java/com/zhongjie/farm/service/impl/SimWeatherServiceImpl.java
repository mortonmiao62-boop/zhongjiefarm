package com.zhongjie.farm.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.SimWeather;
import com.zhongjie.farm.mapper.SimWeatherMapper;
import com.zhongjie.farm.service.SimWeatherService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.List;

/**
 * 模拟天气业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class SimWeatherServiceImpl implements SimWeatherService {

    /** 模拟天气数据访问层 */
    @Resource private SimWeatherMapper mapper;

    /**
     * 查询地块最新一条模拟天气数据
     *
     * @param pid 地块ID
     * @return 最新的模拟天气数据
     */
    @Override
    public SimWeather fetchLatestByPlot(Long pid) {
        SimWeather w = mapper.selectLatestByPlot(pid);
        if (w == null) throw BizException.notFound("该地块暂无实时数据");
        return w;
    }

    /**
     * 查询指定地块的模拟天气数据列表
     *
     * @param pid 地块ID
     * @param limit 条数上限
     * @return 模拟天气数据列表
     */
    @Override
    public List<SimWeather> fetchByPlotId(Long pid, int limit) { return mapper.selectByPlotId(pid, limit); }

    /**
     * 分页查询模拟天气数据
     *
     * @param pid 地块ID
     * @param s 开始时间
     * @param e 结束时间
     * @param pn 页码
     * @param ps 每页条数
     * @return 模拟天气数据列表
     */
    @Override
    public List<SimWeather> fetchPage(Long pid, String s, String e, int pn, int ps) {
        PageHelper.startPage(pn, ps);
        return new PageInfo<>(mapper.selectPage(pid, s, e)).getList();
    }
}
