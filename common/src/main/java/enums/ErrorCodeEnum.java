package enums;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 类功能描述:错误码枚举类
 *
 * @author fbl
 * @date 2020/6/1 9:00
 */
public enum
ErrorCodeEnum {

    /**
     * 分段定义  xx/yy
     *
     * xx:代表模块：10系统模块
     * yy:代表功能模块：
     */
    /****************************** 通用系统错误 **************************************/
    SYS_ERR_GLOBAL(1000, "系統處理異常，請稍後重試"),
    SYS_ERR_CREATE_FAILED(1001, "新增資料失敗"),
    SYS_ERR_UPDATE_FAILED(1002, "修改資料失敗"),
    SYS_ERR_DELETE_FAILED(1003, "刪除資料失敗"),
    SYS_ERR_SEARCH_FAILED(1004, "查詢資料失敗"),
    SYS_ERR_COUNT_FAILED(1005, "查詢資料總數失敗"),
    SYS_ERR_DUPLICATED_DATA(1006, "資料已存在"),
    SYS_ERR_RECORD_NOT_FOUND(1007, "資料不存在"),
    SYS_ERR_CRON(1008, "cron表達式錯誤"),
    SYS_ERR_PRODUCE_CAPTCHA(1009, "驗證碼生成異常"),
    SYS_ERR_TOKEN_SIGNATURE(1010, "無效的登入憑證！"),
    SYS_ERR_REPETITION_SUBMIT(1011, "請勿重複提交請求！"),
    SYS_ERR_TOKEN_EXPIRE(1012, "登入憑證已過期！"),
    SYS_ERR_NO_PERMISSION(1013, "沒有權限執行此操作"),
    SYS_ERR_UPLOAD_TYPE(1014, "不支援的檔案類型"),


    /****************************** http请求错误 **************************************/
    SYS_ERR_HTTP_METHOD_NOT_ALLOWED(2001, "不支援目前請求方法，{0}"),
    SYS_ERR_HTTP_UNSUPPORTED_MEDIA_TYPE(2002, "不支援的媒體類型，{0}"),


    /****************************** 请求校验错误 **************************************/
    SYS_ERR_VALIDATION_MISSING_PARAMS(3001, "請求參數驗證失敗，缺少請求參數：{0}"),
    SYS_ERR_VALIDATION_PARAMS_ERROR(3002, "請求參數驗證失敗，{0}"),
    SYS_ERR_VALIDATION_PARAMS_TYPE_ERROR(3003, "請求參數驗證失敗，{0}:參數類型為{1}"),
    SYS_ERR_VALIDATION_PARAMS_JSON_TYPE_ERROR(3004, "請求參數驗證失敗，{0}：JSON格式不正確"),
    SYS_ERR_VALIDATION_BODY_JSON_TYPE_ERROR(3005, "請求參數驗證失敗，請求內容JSON格式不正確"),

    /****************************** 用户管理 **************************************/
    SYS_ERR_LOGIN_FAIL(3006, "登入失敗，帳號密碼錯誤或該帳號已被停用！"),
    SYS_ERR_PHONE(3007, "市話格式錯誤"),
    SYS_ERR_DEL_ACCOUNT(3010, "用戶不能刪除自己的帳號！"),
    SYS_ERR_ACCOUNT(3011, "該帳號已存在！"),
    SYS_ERR_EXPIRE_CAPTCHA(3012, "驗證碼已過期！"),
    SYS_ERR_CAPTCHA(3013, "驗證碼輸入錯誤！"),
    SYS_ERR_PASSWORD_ERROR(3014, "原密碼輸入錯誤！"),
    SYS_ERR_LOGIN_LOCKED(3015, "登入失敗次數過多，請 15 分鐘後再試"),
    SYS_ERR_USER_HAS_RECORD(3016, "該帳號已有費用、儲值或排課紀錄，不可刪除，請改為停用"),
    SYS_ERR_CHILD_HAS_RECORD(3017, "學生已有排課或報名紀錄，不可刪除"),

    /****************************** 角色管理 **************************************/
    SYS_ERR_ROLE_REPETITION(3020, "角色名重複！"),
    SYS_ERR_ROLE_DELETE(3021, "該角色下有用戶，無法刪除！"),

    /****************************** 企业管理 **************************************/
    SYS_ERR_ENTPR_REPETITION(3030, "企業名稱重複！"),

    /****************************** 部门管理 **************************************/
    SYS_ERR_DEPT_REPETITION(3040, "部門名稱重複！"),
    SYS_ERR_DEPT_DELETE_USER(3041, "該部門中有人員，無法刪除！"),
    SYS_ERR_DEPT_DELETE_CHILD(3041, "該部門中子部門，無法刪除！"),

    /****************************** 权限管理 **************************************/
    SYS_ERR_MENU_CODE_REPETITION(3050, "選單名稱或權限碼重複！"),
    SYS_ERR_DELETE_MENU(3051, "該選單不可刪除！"),


    /****************************** 分隔符 **************************************/
    FEE_ERR_CLASS_CANNOT_DELETE(4001, "課程尚有費用, 不可刪除"),
    CLASS_ERR_CHECKED_CANNOT_UPDATE(4002, "課程已做到課確認, 不可修改"),
    CLASS_ERR_ALREADY_CHECKED(4003, "課程不存在或已做過到課確認，請重新整理後再試"),
    FEE_ERR_NOT_NEW_CANNOT_ROLLBACK(4004, "相關費用已確認出帳，不可變更到課確認"),
    DEPOSIT_ERR_SYSTEM_ROW(4005, "系統產生的扣款紀錄不可手動修改或刪除"),
    CLASS_ERR_OVER_LIMIT(4006, "排課學員人數超過課程人數上限"),
    APPLY_ERR_DUPLICATED(4007, "學員已報名相同日期的同一課程"),
    COURSE_ERR_REFERENCED_CANNOT_DELETE(4008, "課程已有排課或報名資料，不可刪除"),
    FEE_ERR_MAIL_FAILED(4009, "繳費通知寄送失敗"),
    CLASS_ERR_CONFIRM_DATA_MISMATCH(4010, "學員上課資料與排課不符或學費未設定，請重新整理後再試");

    private Integer code;

    private String msg;

    private Object[] params;

    public Integer getCode() {
        return code;
    }

    public String getMsg() {
        return MessageFormat.format(msg, params);
    }

    ErrorCodeEnum(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }


    public ErrorCodeEnum setParam(Object... param) {
        List<Object> list = new ArrayList<>(param.length);
        list.addAll(Arrays.asList(param));
        this.params = list.toArray(new Object[param.length]);
        return this;
    }

}
