package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.nio.file.*;
import java.util.*;

/** Private image bytes. HTTP access must first verify the owning task and photo metadata. */
@Service
public class InspectionPhotoStore {
    @Value("${ai.inspection.photo-dir:./private/inspection-photos}") private String directory;
    public AgentRun.InspectionPhoto save(AgentRun.PhotoInput input) {
        byte[] bytes=validate(input);
        AgentRun.InspectionPhoto photo=new AgentRun.InspectionPhoto();photo.id=UUID.randomUUID().toString();photo.angle=input.angle;
        photo.capturedAt=input.capturedAt;photo.receivedAt=System.currentTimeMillis();
        try {Path target=path(photo.id);Files.createDirectories(target.getParent());Files.write(target,bytes,StandardOpenOption.CREATE_NEW);return photo;}
        catch(Exception e){throw new IllegalStateException("现场照片保存失败，请重试");}
    }
    static byte[] validate(AgentRun.PhotoInput input) {
        if(input==null || input.base64==null || input.base64.length()>2100000) throw BizException.wrongParam("每张压缩照片不能超过约1.5MB");
        TomatoAgentService.validateImage(input.base64);
        if(!Arrays.asList("整株","叶片正面","叶背","果实","其他").contains(input.angle)) throw BizException.wrongParam("请选择照片角度");
        InspectionReview.checkTime(input.capturedAt,"照片拍摄时间");
        byte[] bytes;
        try {bytes=Base64.getDecoder().decode(input.base64.substring(input.base64.indexOf(',')+1));}
        catch(Exception e){throw BizException.wrongParam("照片编码无效");}
        if(bytes.length>1500000) throw BizException.wrongParam("每张压缩照片不能超过1.5MB");
        try(ImageInputStream stream=ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext()) throw new IllegalArgumentException();
            ImageReader reader=readers.next();
            try {reader.setInput(stream);int w=reader.getWidth(0),h=reader.getHeight(0);if(w<1 || h<1 || w>2048 || h>2048 || (long)w*h>4194304)throw new IllegalArgumentException();}
            finally{reader.dispose();}
        }catch(Exception e){throw BizException.wrongParam("照片无法读取或尺寸过大，请通过上传组件重新压缩");}
        return bytes;
    }
    public byte[] read(String id) {
        try {return Files.readAllBytes(path(id));}catch(BizException e){throw e;}catch(Exception e){throw BizException.notFound("现场照片");}
    }
    public String dataUrl(String id){return "data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(read(id));}
    public void discard(String id){try{Files.deleteIfExists(path(id));}catch(Exception ignored){}}
    private Path path(String id) {
        if(id==null || !id.matches("[a-f0-9-]{36}"))throw BizException.wrongParam("无效照片编号");
        Path root=Paths.get(directory).toAbsolutePath().normalize(),target=root.resolve(id+".jpg").normalize();
        if(!target.getParent().equals(root))throw BizException.wrongParam("无效照片路径");return target;
    }
}
