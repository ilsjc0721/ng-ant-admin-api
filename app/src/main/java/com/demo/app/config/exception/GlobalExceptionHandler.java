package com.demo.app.config.exception;

import enums.ErrorCodeEnum;
import exception.CustomException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import result.Result;

import java.util.stream.Collectors;


/**
 * @program: fire_control
 * @description: 处理自定义的业务异常
 * @author: fbl
 * @create: 2021-01-15 16:21
 **/
@ControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 重复提交
     *
     * @return
     */
    @ExceptionHandler(value = RepetitionSubmitException.class)
    @ResponseBody
    public Result repetitionSubmitException() {
        return Result.failure(ErrorCodeEnum.SYS_ERR_REPETITION_SUBMIT);
    }

    /**
     * 账号或密码错误
     *
     * @return
     */
    @ExceptionHandler(value = UserPasswordNotMatchException.class)
    @ResponseBody
    public Result userPasswordNotMatchException() {
        return Result.failure(ErrorCodeEnum.SYS_ERR_LOGIN_FAIL);
    }

    /**
     * 参数提交错误
     *
     * @return
     */
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    @ResponseBody
    public Result methodArgumentNotValidException(MethodArgumentNotValidException e) {
        // 只回欄位的驗證訊息，不把內部類別與方法簽章回給用戶端
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage).collect(Collectors.joining("；"));
        return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_PARAMS_ERROR.getCode(), "請求參數驗證失敗，" + message);
    }

    /**
     * 權限不足（@PreAuthorize 未通過）
     */
    @ExceptionHandler(value = AccessDeniedException.class)
    @ResponseBody
    public Result accessDeniedException() {
        return Result.failure(ErrorCodeEnum.SYS_ERR_NO_PERMISSION);
    }

    /**
     * 業務邏輯主動拋出的錯誤，訊息可直接給使用者看
     */
    @ExceptionHandler(value = CustomException.class)
    @ResponseBody
    public Result customException(CustomException e) {
        Integer code = e.getCode() == null ? ErrorCodeEnum.SYS_ERR_GLOBAL.getCode() : e.getCode();
        return Result.failure(code, e.getMessage());
    }
}
