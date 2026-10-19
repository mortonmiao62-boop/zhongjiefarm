package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 文件上传接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/upload")
public class UploadController {

    private static final String[] IMG_EXT = {"jpg", "jpeg", "png", "gif", "webp"};
    private static final String[] VID_EXT = {"mp4", "webm", "mov"};

    /**
     * 上传图片
     *
     * @param file 上传的图片文件
     * @return 上传后的文件访问路径
     */
    @AdminOnly
    @PostMapping("/image")
    public FarmResponse<String> image(@RequestParam("file") MultipartFile file) {
        return save(file, IMG_EXT);
    }

    /**
     * 上传视频
     *
     * @param file 上传的视频文件
     * @return 上传后的文件访问路径
     */
    @AdminOnly
    @PostMapping("/video")
    public FarmResponse<String> video(@RequestParam("file") MultipartFile file) {
        return save(file, VID_EXT);
    }

    /**
     * 保存上传文件
     *
     * @param file 上传的文件
     * @param allowed 允许的文件扩展名数组
     * @return 上传后的文件访问路径
     */
    private FarmResponse<String> save(MultipartFile file, String[] allowed) {
        if (file == null || file.isEmpty()) return FarmResponse.fail("请选择要上传的文件");
        String original = file.getOriginalFilename();
        String ext = "";
        if (original != null && original.lastIndexOf('.') >= 0) {
            ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase();
        }
        boolean ok = false;
        for (String a : allowed) { if (a.equals(ext)) { ok = true; break; } }
        if (!ok) return FarmResponse.fail("不支持的文件类型，仅允许：" + String.join("/", allowed));
        if (file.getSize() > 10 * 1024 * 1024) return FarmResponse.fail("文件过大（上限 10MB）");
        try {
            String dir = System.getProperty("user.dir") + "/uploads/";
            Files.createDirectories(Paths.get(dir));
            // 仅保留文件名，杜绝路径穿越（../）
            String base = original == null ? "file" : original;
            if (base.contains("/")) base = base.substring(base.lastIndexOf('/') + 1);
            if (base.contains("\\")) base = base.substring(base.lastIndexOf('\\') + 1);
            String name = UUID.randomUUID().toString().substring(0, 8) + "_" + base;
            file.transferTo(new File(dir + name));
            return FarmResponse.okMsg("上传成功", "/uploads/" + name);
        } catch (Exception e) {
            return FarmResponse.fail("上传失败");
        }
    }
}
