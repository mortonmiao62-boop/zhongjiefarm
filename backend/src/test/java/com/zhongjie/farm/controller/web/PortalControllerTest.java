package com.zhongjie.farm.controller.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 验证 Web 入口指向可直接访问的静态文件；不启动数据库或气象定时任务。 */
class PortalControllerTest {
    @ParameterizedTest
    @ValueSource(strings = {"/", "/home", "/ai", "/ai/"})
    void workspaceEntrypointsRedirectToStaticIndex(String path) throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PortalController()).build();
        mvc.perform(get(path))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/ai/index.html"));
    }
}
