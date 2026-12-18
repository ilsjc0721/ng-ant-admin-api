package com.demo.app.config.jwt;

import com.demo.app.config.redis.RedisCache;
import enums.TokenEnum;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import model.dto.sys.user.RedisUserDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import util.StringUtils;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @program: spring-security
 * @description:
 * @author: fbl
 * @create: 2020-12-02 14:08
 **/
@Component
public class JwtTokenUtils {

    @Autowired
    RedisCache redisCache;

    /**
     * 创建token
     */
    public String createToken(RedisUserDto user) {

        byte[] keyBytes = Decoders.BASE64.decode(TokenEnum.SECRET.getValue());
        Key key = Keys.hmacShaKeyFor(keyBytes);

        HashMap<String, Object> map = new HashMap<>();
        // 转换成字符串
        String permissionStr = String.join(",", user.getPermissions());
        map.put(TokenEnum.ROLE_CLAIMS.getValue(), permissionStr);
        map.put(TokenEnum.USER_ID.getValue(), user.getUser().getId());
        String token = Jwts.builder()
                .signWith(key, SignatureAlgorithm.HS512)
                // 这里要早set一点，放到后面会覆盖别的字段
                .setClaims(map)
                .setIssuer(TokenEnum.ISS.getValue())
                .setSubject(user.getUser().getUserName())
                .setIssuedAt(new Date())
                // 过期时间由redis控制，jwt不再设置过期时间
                //.setExpiration(new Date(System.currentTimeMillis() + TokenEnum.EXPIRATION.getTime() * 1000))
                .compact();

        // 置入redis
        user.setToken(token);
        user.setLoginTime(System.currentTimeMillis());
        // 当前时间加上过期时间（一个小时）的毫秒数
        Long expireTime = user.getLoginTime() + (long) TokenEnum.EXPIRATION.getTime() * TokenEnum.MILLIS_SECOND.getTime();
        user.setExpireTime(expireTime);
        refreshToken(user);
        String indexKey = USER_TOKENS_KEY + user.getUser().getId();
        redisCache.setCacheMapValue(indexKey, token, 1);
        redisCache.expire(indexKey, MAX_LOGIN_MILLIS, TimeUnit.MILLISECONDS);
        return token;
    }


    /**
     * 刷新令牌有效期
     *
     * @param redisUserDto 登录信息
     */
    public void refreshToken(RedisUserDto redisUserDto) {
        // redis超时时间
        Integer timeout = TokenEnum.EXPIRATION.getTime();
        // 置入redis
        redisCache.setCacheObject(redisUserDto.getToken(), redisUserDto, timeout, TimeUnit.SECONDS);
    }

    /**
     * 验证令牌有效期，相差不足20分钟，自动刷新缓存
     *
     * @param redisUserDto
     * @return 令牌
     */
    public void verifyToken(RedisUserDto redisUserDto) {
        long expireTime = redisUserDto.getExpireTime();
        long currentTime = System.currentTimeMillis();
        if (expireTime - currentTime <= TokenEnum.MILLIS_MINUTE_TEN.getTime()) {
            refreshToken(redisUserDto);
        }
    }


    /** 一次登入最長可用時間；持續使用也不會超過，避免登入狀態永不過期 */
    private static final long MAX_LOGIN_MILLIS = 24L * 60 * 60 * 1000;

    public RedisUserDto getRedisUser(String token) {
        RedisUserDto redisUserDto = redisCache.getCacheObject(token);
        if (Objects.nonNull(redisUserDto)) {
            Long loginTime = redisUserDto.getLoginTime();
            if (loginTime != null && System.currentTimeMillis() - loginTime > MAX_LOGIN_MILLIS) {
                redisCache.deleteObject(token);
                return null;
            }
            return redisUserDto;
        }
        return null;
    }

    /** 每位使用者目前有哪些 token，踢人時用（Redis 的 key 是序列化過的，無法用樣式掃描） */
    private static final String USER_TOKENS_KEY = "login_tokens:";

    /**
     * 讓指定使用者的登入全部失效（停用、刪除、改角色、改密碼時用）。
     * 只踢得到這版上線後才登入的；更早的登入沒有索引，靠 24 小時上限自然失效。
     *
     * @param exceptToken 要保留的 token（改自己密碼時保留目前這個登入），沒有就傳 null
     */
    public void kickUser(Integer userId, String exceptToken) {
        String indexKey = USER_TOKENS_KEY + userId;
        Map<String, Object> tokens = redisCache.getCacheMap(indexKey);
        if (tokens == null) {
            return;
        }
        for (String token : tokens.keySet()) {
            if (!token.equals(exceptToken)) {
                redisCache.deleteObject(token);
            }
        }
        redisCache.deleteObject(indexKey);
        if (exceptToken != null && tokens.containsKey(exceptToken)) {
            redisCache.setCacheMapValue(indexKey, exceptToken, 1);
            redisCache.expire(indexKey, MAX_LOGIN_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    /**
     * 删除用户身份信息
     */
    public void delLoginUser(String token) {
        if (StringUtils.isNotEmpty(token)) {
            redisCache.deleteObject(token);
        }
    }

    /**
     * 是否已过期
     */
    public static boolean isExpiration(String token) {
        try {
            return getTokenBody(token).getExpiration().before(new Date());
        } catch (ExpiredJwtException e) {
            return e.getClaims().getExpiration().before(new Date());
        }
    }

    /**
     * 获取token
     *
     * @param token
     * @return
     */
    private static Claims getTokenBody(String token) throws SignatureException{
        return Jwts.parser()
                .setSigningKey(TokenEnum.SECRET.getValue())
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 获取用户权限
     *
     * @param token
     * @return
     */
    public static String getUserPermission(String token) throws SignatureException{
        return (String) getTokenBody(token).get(TokenEnum.ROLE_CLAIMS.getValue());
    }

    /**
     * 获取用户id
     *
     * @param token
     * @return
     */
    public static Integer getUserId(String token) {
        try {
            return (Integer) getTokenBody(token).get(TokenEnum.USER_ID.getValue());
        } catch (ExpiredJwtException e) {
            return (Integer) e.getClaims().get(TokenEnum.USER_ID.getValue());
        }

    }

}

