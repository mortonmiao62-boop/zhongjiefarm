package com.zhongjie.farm.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.sql.SQLIntegrityConstraintViolationException;

/**
 * 全局异常处理器（处理业务异常与数据库异常）
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestControllerAdvice
public class SqlExceptionHandler {
    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(SqlExceptionHandler.class);
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public org.springframework.http.ResponseEntity<FarmResponse<Void>> onMethod(org.springframework.web.HttpRequestMethodNotSupportedException e) {
        return org.springframework.http.ResponseEntity.status(405).body(FarmResponse.fail(405,"当前服务不支持此操作，请更新并重启后端后重试"));
    }

    /**
     * 处理业务异常
     *
     * @param e 业务异常
     * @return 失败响应
     */
    @ExceptionHandler(BizException.class)
    public FarmResponse<Void> onBiz(BizException e) {
        log.warn("业务异常 code={}", e.getErrCode());
        return FarmResponse.fail(e.getErrCode(), e.getMessage());
    }

    /**
     * 处理唯一键冲突异常
     *
     * @param e 唯一键冲突异常
     * @return 失败响应
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public FarmResponse<Void> onDup(DuplicateKeyException e) {
        String tip = "数据重复";
        Throwable c = e.getCause();
        if (c instanceof SQLIntegrityConstraintViolationException && c.getMessage() != null) {
            String d = c.getMessage();
            if (d.contains("uk_phone")) tip = "该手机号已注册";
            else if (d.contains("uk_plot_code")) tip = "该地块编号已占用";
            else if (d.contains("uk_login_account")) tip = "该账号已存在";
        }
        return FarmResponse.fail(409, tip);
    }

    /**
     * 处理数据完整性约束异常
     *
     * @param e 数据完整性异常
     * @return 失败响应
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public FarmResponse<Void> onInt(DataIntegrityViolationException e) {
        return FarmResponse.fail(400, "数据关联异常，请检查后重试");
    }

    /**
     * 处理其他未捕获异常
     *
     * @param e 异常
     * @return 失败响应
     */
    @ExceptionHandler(Exception.class)
    public FarmResponse<Void> onElse(Exception e) {
        log.error("未处理异常", e);
        return FarmResponse.fail(500, "服务内部异常");
    }
}
