package com.travelplanner.auth;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.travelplanner.common.ApiException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final Map<String, Long> tokens = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public AuthResponse register(String username, String password) {
        String normalized = normalizeUsername(username);
        validatePassword(password);
        if (userMapper.selectCount(new QueryWrapper<UserEntity>().eq("username", normalized)) > 0) {
            throw new ApiException(400, "用户名已存在");
        }

        UserEntity user = new UserEntity();
        user.setUsername(normalized);
        user.setPasswordHash(hashPassword(password));
        userMapper.insert(user);
        return createToken(user);
    }

    public AuthResponse login(String username, String password) {
        String normalized = normalizeUsername(username);
        UserEntity user = userMapper.selectOne(new QueryWrapper<UserEntity>().eq("username", normalized));
        if (user == null || !matches(password, user.getPasswordHash())) {
            throw new ApiException(401, "用户名或密码错误");
        }
        return createToken(user);
    }

    public UserView currentUser(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new ApiException(404, "用户不存在");
        }
        return new UserView(user.getId(), user.getUsername());
    }

    public Long userIdByToken(String token) {
        Long userId = tokens.get(token);
        if (userId == null) {
            throw new ApiException(401, "登录已失效，请重新登录");
        }
        return userId;
    }

    private AuthResponse createToken(UserEntity user) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, user.getId());
        return new AuthResponse(token, user.getId(), user.getUsername());
    }

    private static String normalizeUsername(String username) {
        if (username == null || username.trim().length() < 3 || username.trim().length() > 20) {
            throw new ApiException(400, "用户名长度需为3到20位");
        }
        return username.trim();
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 4) {
            throw new ApiException(400, "密码至少4位");
        }
    }

    private String hashPassword(String password) {
        byte[] salt = new byte[16];
        secureRandom.nextBytes(salt);
        String saltHex = HexFormat.of().formatHex(salt);
        return saltHex + "$" + sha256(saltHex + password);
    }

    private static boolean matches(String password, String stored) {
        String[] parts = stored.split("\\$", 2);
        if (parts.length != 2 || password == null) {
            return false;
        }
        return MessageDigest.isEqual(
            sha256(parts[0] + password).getBytes(StandardCharsets.UTF_8),
            parts[1].getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256不可用", exception);
        }
    }

    public record AuthResponse(String token, Long userId, String username) {
    }

    public record UserView(Long id, String username) {
    }
}
