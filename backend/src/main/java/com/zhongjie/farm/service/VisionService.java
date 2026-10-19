package com.zhongjie.farm.service;

import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 农作物病虫害拍照识病服务（多模态）
 * <p>调用视觉大模型识别作物照片中的病虫害，返回结构化诊断建议。</p>
 *
 * @author 茫茫然
 * @date 2026-10-05
 */
@Service
public class VisionService {

    /** DashScope 客户端 */
    @Resource
    private DashScopeClient dashScopeClient;

    /** 识病提示词：约束模型输出结构化、可读、可执行的诊断结果 */
    private static final String PROMPT =
            "你是农业植保专家。请识别图中农作物的病虫害或异常，并严格按以下格式用中文输出：\n" +
            "【病害名称】…\n" +
            "【症状判断】…\n" +
            "【防治建议】…\n" +
            "【注意事项】…\n" +
            "若图片无法判断或不是农作物，请如实说明。最后补充一句：以上结果由AI生成，仅供参考，请结合实地情况或咨询农技人员确认。";

    /**
     * 识别图片中的农作物病虫害
     *
     * @param imageBase64 图片 base64（可含 data URI 前缀）
     * @return 诊断文本，识别失败返回 null
     */
    public String diagnose(String imageBase64) {
        return dashScopeClient.vision(imageBase64, PROMPT);
    }
}
