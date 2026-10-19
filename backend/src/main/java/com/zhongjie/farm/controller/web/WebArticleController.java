package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.Article;
import com.zhongjie.farm.mapper.ArticleMapper;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;

/**
 * 科普文章接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/article")
public class WebArticleController {

    /** 文章数据访问层 */
    @Resource
    private ArticleMapper articleMapper;

    // 前台科普页 + 后台管理共用（公开只读）
    /**
     * 查询文章列表
     *
     * @return 文章列表
     */
    @GetMapping("/list")
    public FarmResponse<List<Article>> list() {
        return FarmResponse.ok(articleMapper.selectAll());
    }

    /**
     * 发布文章
     *
     * @param article 文章对象
     * @return 新增文章的编号
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody Article article) {
        if (article.getTitle() == null || article.getTitle().trim().isEmpty())
            return FarmResponse.fail(400, "标题不能为空");
        articleMapper.insertOne(article);
        return FarmResponse.okMsg("文章已发布", article.getArticleId());
    }

    /**
     * 修改文章
     *
     * @param article 文章对象
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody Article article) {
        articleMapper.updateOne(article);
        return FarmResponse.okMsg("文章已更新");
    }

    /**
     * 删除文章
     *
     * @param articleId 文章编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/remove/{articleId}")
    public FarmResponse<Void> remove(@PathVariable Long articleId) {
        articleMapper.deleteById(articleId);
        return FarmResponse.okMsg("文章已删除");
    }
}
