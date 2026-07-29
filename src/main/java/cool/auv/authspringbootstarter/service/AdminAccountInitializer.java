package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.config.security.AdminBootstrapProperties;
import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysRole;
import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.enums.ActiveStatusEnum;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;

/**
 * 幂等创建默认管理员角色和账号，并将全部有效权限赋予管理员角色。
 */
public class AdminAccountInitializer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final EntityManager entityManager;
    private final AdminBootstrapProperties properties;
    private final String tenantId;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AdminAccountInitializer(
            EntityManager entityManager,
            AdminBootstrapProperties properties,
            String tenantId) {
        this.entityManager = entityManager;
        this.properties = properties;
        this.tenantId = tenantId;
    }

    @Transactional
    public void initialize() {
        if (!properties.isEnabled()) {
            return;
        }
        validateConfiguration();

        SysRole adminRole = getOrCreateAdminRole();
        List<SysPermission> activePermissions = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.status is null
                           or permission.status = true
                        order by permission.id
                        """, SysPermission.class)
                .getResultList();
        adminRole.getPermissionSet().addAll(activePermissions);

        SysUser adminUser = getOrCreateAdminUser();
        adminUser.getRoleSet().add(adminRole);
        entityManager.flush();

        LOGGER.info(
                "默认管理员 {} 已绑定角色 {} 和 {} 个有效权限",
                properties.getUsername(),
                properties.getRoleCode(),
                activePermissions.size());
    }

    private SysRole getOrCreateAdminRole() {
        List<SysRole> roles = entityManager.createQuery("""
                        select role
                        from SysRole role
                        where role.tenantId = :tenantId
                          and role.code = :roleCode
                        order by role.id
                        """, SysRole.class)
                .setParameter("tenantId", tenantId)
                .setParameter("roleCode", properties.getRoleCode())
                .getResultList();

        if (roles.size() > 1) {
            throw new IllegalStateException(
                    "默认租户存在重复管理员角色: " + properties.getRoleCode());
        }
        if (!roles.isEmpty()) {
            SysRole role = roles.getFirst();
            if (!StringUtils.hasText(role.getName())) {
                role.setName(properties.getRoleName());
            }
            role.setIsSuperAdmin(true);
            if (role.getPermissionSet() == null) {
                role.setPermissionSet(new HashSet<>());
            }
            return role;
        }

        SysRole role = new SysRole()
                .setName(properties.getRoleName())
                .setCode(properties.getRoleCode())
                .setIsSuperAdmin(true)
                .setPermissionSet(new HashSet<>());
        role.setTenantId(tenantId);
        entityManager.persist(role);
        return role;
    }

    private SysUser getOrCreateAdminUser() {
        List<SysUser> users = entityManager.createQuery("""
                        select user
                        from SysUser user
                        where user.username = :username
                        order by user.id
                        """, SysUser.class)
                .setParameter("username", properties.getUsername())
                .getResultList();

        if (users.size() > 1) {
            throw new IllegalStateException(
                    "存在重复管理员账号: " + properties.getUsername());
        }
        if (!users.isEmpty()) {
            SysUser user = users.getFirst();
            if (!tenantId.equals(user.getTenantId())) {
                throw new IllegalStateException(
                        "管理员账号已被其他租户占用: " + properties.getUsername());
            }
            initializeCollections(user);
            return user;
        }

        SysUser user = new SysUser()
                .setUsername(properties.getUsername())
                .setRealName(properties.getRealName())
                .setPassword(passwordEncoder.encode(properties.getPassword()))
                .setStatus(ActiveStatusEnum.ACTIVE)
                .setRoleSet(new HashSet<>())
                .setPermissionSet(new HashSet<>());
        user.setTenantId(tenantId);
        entityManager.persist(user);
        LOGGER.warn(
                "已创建默认管理员账号 {}，请在首次登录后立即修改初始密码",
                properties.getUsername());
        return user;
    }

    private void initializeCollections(SysUser user) {
        if (user.getRoleSet() == null) {
            user.setRoleSet(new HashSet<>());
        }
        if (user.getPermissionSet() == null) {
            user.setPermissionSet(new HashSet<>());
        }
    }

    private void validateConfiguration() {
        requireText(properties.getUsername(), "username");
        requireText(properties.getPassword(), "password");
        requireText(properties.getRoleCode(), "role-code");
        requireText(properties.getRoleName(), "role-name");
        requireText(tenantId, "app.default-tenantId");
    }

    private void requireText(String value, String property) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(
                    "默认管理员初始化配置不能为空: " + property);
        }
    }
}
