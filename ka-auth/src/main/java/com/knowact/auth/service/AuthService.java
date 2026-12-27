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

/**
 * 认证核心业务类：登录、注册、查询当前用户与租户成员。
 * 只操作 t_user / t_tenant 两张表，并通过 JwtUtil 签发令牌。
 */
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，实现构造器注入
public class AuthService {

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;

    /** JWT 签名密钥，来自 Nacos 公共配置 knowact-common.yaml（值为环境变量 KNOWACT_JWT_SECRET） */
    @Value("${knowact.jwt.secret}")
    private String jwtSecret;
    /** JWT 有效期（小时），默认 168 小时（7 天） */
    @Value("${knowact.jwt.expire-hours:168}")
    private long expireHours;

    /**
     * 登录：校验用户名密码，成功后签发 JWT 并返回用户信息。
     * 步骤：判空 -> 按用户名查库 -> BCrypt 比对密码 -> 检查账号状态 -> 生成令牌
     */
    public AuthResponse login(LoginRequest req) {
        // 1. 基础判空
        if (req.getUsername() == null || req.getPassword() == null) {
            throw new BizException("用户名和密码不能为空");
        }
        // 2. 根据用户名查用户（注解 SQL：select * from t_user where username = ?）
        User user = userMapper.findByUsername(req.getUsername().trim());
        // 3. 用户不存在，或明文密码与数据库中的 BCrypt 哈希不匹配，统一提示“用户名或密码错误”
        if (user == null || !BCrypt.checkpw(req.getPassword(), user.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        // 4. status 为 1 表示正常，其他值视为禁用
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException("账号已被禁用");
        }
        // 5. 生成 token 并组装返回结果
        return buildResponse(user);
    }

    /**
     * 注册：
     * - 填了 tenantCode：加入已有租户，角色为 USER；
     * - 没填 tenantCode：新建一个租户（code 为 T + 6 位随机大写串），注册人角色为 ADMIN。
     * @Transactional 表示整个方法在一个事务里：建租户和建用户要么都成功，要么都回滚。
     */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        // 1. 参数校验：用户名至少 3 位、密码至少 6 位
        if (req.getUsername() == null || req.getUsername().trim().length() < 3) {
            throw new BizException("用户名至少 3 个字符");
        }
        if (req.getPassword() == null || req.getPassword().length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        String username = req.getUsername().trim();
        // 2. 用户名全局唯一校验
        if (userMapper.findByUsername(username) != null) {
            throw new BizException("用户名已存在");
        }

        // 3. 决定用户所属租户和角色
        Tenant tenant;
        String role;
        if (req.getTenantCode() != null && !req.getTenantCode().isBlank()) {
            // 3.1 填了租户代码：查找已有租户，找不到则报错
            tenant = tenantMapper.findByCode(req.getTenantCode().trim());
            if (tenant == null) {
                throw new BizException("租户代码不存在，可留空以创建新租户");
            }
            // 加入已有租户的人只能是普通用户
            role = "USER";
        } else {
            // 3.2 没填租户代码：创建新租户
            tenant = new Tenant();
            // 租户名称优先用请求里的 tenantName，没有就用“用户名 + 的团队”
            tenant.setName(req.getTenantName() != null && !req.getTenantName().isBlank()
                    ? req.getTenantName().trim() : username + " 的团队");
            // 自动生成租户代码，例如 T8F3K2QZ
            tenant.setCode("T" + RandomUtil.randomStringUpper(6));
            // 插入后 tenant.id 会被自动回填（Mapper 上配置了 @Options(useGeneratedKeys = true)）
            tenantMapper.insert(tenant);
            // 新建租户的注册人就是管理员
            role = "ADMIN";
        }

        // 4. 组装用户对象：密码用 BCrypt 加密后再入库，绝不存明文
        User user = new User();
        user.setTenantId(tenant.getId());
        user.setUsername(username);
        user.setPassword(BCrypt.hashpw(req.getPassword(), BCrypt.gensalt()));
        // 昵称没填就用用户名代替
        user.setNickname(req.getNickname() != null && !req.getNickname().isBlank() ? req.getNickname().trim() : username);
        user.setRole(role);
        // 插入后 user.id 会被自动回填
        userMapper.insert(user);
        // 5. 注册即登录，直接签发 token 返回
        return buildResponse(user);
    }

    /**
     * 查询当前登录用户信息。
     * UserContext.userId() 来自 ka-common 的 UserContextFilter：它从网关头 X-User-Id 恢复用户上下文。
     */
    public UserVO me() {
        User user = userMapper.findById(UserContext.userId());
        if (user == null) {
            throw new BizException(401, "用户不存在");
        }
        // 顺便查出租户名称一起返回
        return toVO(user, tenantMapper.findById(user.getTenantId()));
    }

    /**
     * 查询当前租户的全部成员。
     * UserContext.tenantId() 来自网关头 X-Tenant-Id，天然带租户隔离。
     */
    public List<UserVO> listTenantUsers() {
        return userMapper.listByTenant(UserContext.tenantId()).stream()
                .map(u -> toVO(u, null)) // 列表场景不需要租户名，传 null 省一次查询
                .toList();
    }

    /**
     * 生成登录/注册响应：签发 JWT + 转换用户信息为 VO。
     * JWT payload 包含 uid、tid、username、role，网关后续靠它识别身份和租户。
     */
    private AuthResponse buildResponse(User user) {
        Tenant tenant = tenantMapper.findById(user.getTenantId());
        String token = JwtUtil.create(jwtSecret, expireHours, user.getId(), user.getTenantId(), user.getUsername(), user.getRole());
        return new AuthResponse(token, toVO(user, tenant));
    }

    /**
     * 实体 User 转前端展示用的 UserVO（去掉密码等敏感字段）。
     */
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
