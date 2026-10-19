package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.Article;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 文章数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ArticleMapper {
    /**
     * 查询全部文章
     *
     * @return 文章列表
     */
    List<Article> selectAll();
    /**
     * 根据文章ID查询单条文章
     *
     * @param articleId 文章ID
     * @return 文章
     */
    Article selectById(@Param("articleId") Long articleId);
    /**
     * 新增单条文章
     *
     * @param article 文章
     * @return 影响行数
     */
    int insertOne(Article article);
    /**
     * 更新单条文章
     *
     * @param article 文章
     * @return 影响行数
     */
    int updateOne(Article article);
    /**
     * 根据文章ID删除文章
     *
     * @param articleId 文章ID
     * @return 影响行数
     */
    int deleteById(@Param("articleId") Long articleId);
}
