package com.zack.push.server.controller.advice;

import com.zack.push.server.common.ApiResponse;
import com.zack.push.server.common.BusinessException;
import com.zack.push.server.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常，预期内的打warn */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        log.warn("business error: {} - {}", e.getErrorCode(), e.getMessage());
        return build(e.getErrorCode(), e.getMessage());
    }

    /** 系统内部错误，兜底 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexcepted(Exception e) {
        log.error("unexpected error", e);
        return build(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getDefaultMsg());
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        ErrorCode code;
        if (status.is5xxServerError()) {
            log.error("Spring MVC request failed", ex);
            code = ErrorCode.INTERNAL_ERROR;
        } else if (status.value() == 400) {
            code = ErrorCode.BAD_REQUEST;
        } else {
            code = ErrorCode.BAD_REQUEST;
        }

        return super.handleExceptionInternal(
                ex, ApiResponse.fail(code, code.getDefaultMsg()),
                headers, status, request);
    }


    private ResponseEntity<ApiResponse<Void>> build(ErrorCode ec, String msg) {
        return ResponseEntity.status(ec.getHttpStatus()).body(ApiResponse.fail(ec, msg));
    }
}
