package com.knowact.auth.service;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.knowact.auth.dto.AuthResponse;
import com.knowact.auth.dto.LoginRequest;
import com.knowact.auth.dto.RegisterRequest;
import com.knowact.auth.dto.UserVO;
import com.knowact.auth.entity.Tenant;
import com.knowact.auth.entity.User;
import com.knowact.auth.mapper.TenantMapper;
import com.knowact.auth.mapper.UserMapper;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;

    @Value("${knowact.jwt.secret}")
    private String jwtSecret;
    @Value("${knowact.jwt.expire-hours:168}")
    private long expireHours;

    public AuthResponse login(LoginRequest req) {
        if (req.getUsername() == null || req.getPassword() == null) {
            throw new BizException("用户名和密码不能为空");
        }
        User user = userMapper.findByUsername(req.getUsername().trim());
        if (user == null || !BCrypt.checkpw(req.getPassword(), user.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException("账号已被禁用");
        }
        return buildResponse(user);
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.getUsername() == null || req.getUsername().trim().length() < 3) {
            throw new BizException("用户名至少 3 个字符");
        }
        if (req.getPassword() == null || req.getPassword().length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        String username = req.getUsername().trim();
        if (userMapper.findByUsername(username) != null) {
            throw new BizException("用户名已存在");
        }

        Tenant tenant;
        String role;
        if (req.getTenantCode() != null && !req.getTenantCode().isBlank()) {
            tenant = tenantMapper.findByCode(req.getTenantCode().trim());
            if (tenant == null) {
                throw new BizException("租户代码不存在，可留空以创建新租户");
            }
            role = "USER";
        } else {
            tenant = new Tenant();
            tenant.setName(req.getTenantName() != null && !req.getTenantName().isBlank()
                    ? req.getTenantName().trim() : username + " 的团队");
            tenant.setCode("T" + RandomUtil.randomStringUpper(6));
            tenantMapper.insert(tenant);
            role = "ADMIN";
        }

        User user = new User();
        user.setTenantId(tenant.getId());
        user.setUsername(username);
        user.setPassword(BCrypt.hashpw(req.getPassword(), BCrypt.gensalt()));
        user.setNickname(req.getNickname() != null && !req.getNickname().isBlank() ? req.getNickname().trim() : username);
        user.setRole(role);
        userMapper.insert(user);
        return buildResponse(user);
    }

    public UserVO me() {
        User user = userMapper.findById(UserContext.userId());
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        return toVO(user, tenantMapper.findById(user.getTenantId()));
    }

    public List<UserVO> listTenantUsers() {
        return userMapper.listByTenant(UserContext.tenantId()).stream()
                .map(u -> toVO(u, null))
                .toList();
    }

    private AuthResponse buildResponse(User user) {
        Tenant tenant = tenantMapper.findById(user.getTenantId());
        String token = JwtUtil.create(jwtSecret, expireHours, user.getId(), user.getTenantId(), user.getUsername(), user.getRole());
        return new AuthResponse(token, toVO(user, tenant));
    }

    private UserVO toVO(User user, Tenant tenant) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole());
        vo.setTenantId(user.getTenantId());
        vo.setTenantName(tenant == null ? null : tenant.getName());
        return vo;
    }
}
