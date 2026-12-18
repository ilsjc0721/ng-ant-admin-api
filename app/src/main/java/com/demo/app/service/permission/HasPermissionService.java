package com.demo.app.service.permission;

import com.demo.app.config.jwt.JwtTokenUtils;
import enums.TokenEnum;
import model.dto.sys.user.RedisUserDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import util.ServletUtils;
import util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import util.SecurityUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * @program: springBoot-demo - 副本
 * @description:
 * @author: fbl
 * @create: 2021-09-10 14:11
 **/
@Service("ss")
public class HasPermissionService {
    @Autowired
    private JwtTokenUtils jwtTokenUtils;

    /**
     * 验证用户是否具备某权限
     *
     * @param permission 权限字符串
     * @return 用户是否具备某权限
     */
    public boolean hasPer(String permission) {
        if (StringUtils.isEmpty(permission)) {
            return false;
        }
        RedisUserDto redisUser = isRedisHave();
        if (Objects.isNull(redisUser) || CollectionUtils.isEmpty(redisUser.getPermissions())) {
            return false;
        }
        return hasPermissions(redisUser.getPermissions(), permission);
    }

    public boolean hasAnyPer(String permission){
        if (StringUtils.isEmpty(permission)) {
            return false;
        }
        RedisUserDto redisUser = isRedisHave();
        if (Objects.isNull(redisUser) || CollectionUtils.isEmpty(redisUser.getPermissions())) {
            return false;
        }
        return hasAnyPermissions(redisUser.getPermissions(), permission);
    }

    /** 只有後台管理者才會有的權限碼，任一個成立就視為管理者 */
    private static final List<String> MANAGER_CODES = Arrays.asList(
            "default:system:account:edit", "default:system:account:add", "default:system:account:del",
            "default:system:role-manager:set-role", "default:system:menu:edit");

    /**
     * 是否為後台管理者。
     * 正式資料庫的選單權限碼無法事先確認，所以各端點都用「該頁權限碼 或 管理者」判斷，避免管理者被鎖在外面。
     */
    public boolean isManager() {
        Set<String> permissions = SecurityUtils.getLoginUser().getPermissions();
        return permissions != null && MANAGER_CODES.stream().anyMatch(permissions::contains);
    }

    /** 具備指定權限碼，或是管理者 */
    public boolean hasPerOrManager(String permission) {
        Set<String> permissions = SecurityUtils.getLoginUser().getPermissions();
        return (permissions != null && permissions.contains(permission)) || isManager();
    }

    /** 登入者的使用者 id */
    public Integer currentUserId() {
        return SecurityUtils.getLoginUser().getUser().getId();
    }

    /** 是否為本人，或是管理者 */
    public boolean isSelfOrManager(Integer userId) {
        return Objects.equals(currentUserId(), userId) || isManager();
    }

    /**
     * redis 中是否有该用户以及该用户是否有权限
     *
     * @return
     */
    private RedisUserDto isRedisHave(){
        HttpServletRequest request = ServletUtils.getRequest();
        String tokenHeader = request.getHeader(TokenEnum.TOKEN_HEADER.getValue());
        String token = tokenHeader.replace(TokenEnum.TOKEN_PREFIX.getValue(), "");
        return jwtTokenUtils.getRedisUser(token);
    }

    /**
     * 判断是否包含权限
     *
     * @param permissions 权限列表
     * @param permission  权限字符串
     * @return 用户是否具备某权限
     */
    private boolean hasPermissions(Set<String> permissions, String permission) {
        return permissions.contains(StringUtils.trim(permission));
    }

    /**
     * 判断是否包含任意权限
     *
     * @param permissions 权限列表
     * @param permission  权限字符串
     * @return 用户是否具备某权限
     */
    private boolean hasAnyPermissions(Set<String> permissions, String permission){
        String[] split = permission.split(",");
        boolean has = false;
        for (String paramPer : split) {
            for (String sourcePer : permissions) {
                if(paramPer.equals(sourcePer)){
                    has = true;
                    break;
                }
            }
        }
        return has;
    }
}
