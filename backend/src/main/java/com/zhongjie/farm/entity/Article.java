package com.zhongjie.farm.entity;

import lombok.Data;
import java.util.Date;

/**
 * 科普文章实体类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Data
public class Article {
    /** 文章ID */
    private Long articleId;
    /** 文章标题 */
    private String title;
    /** 文章内容 */
    private String content;
    /** 封面图片 */
    private String coverImage;
    /** 创建时间 */
    private Date createTime;
}
