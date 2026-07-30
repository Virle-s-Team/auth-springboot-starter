package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.config.security.PermissionInitializationProperties.Mode;
import cool.auv.authspringbootstarter.entity.SysPermission;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 根据第三方应用提供的清单校验或同步自定义页面路由。
 */
public class AuthManagedRouteInitializer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AuthManagedRouteInitializer.class);
    private static final String MENU = "MENU";

    private final EntityManager entityManager;
    private final ManagedRouteManifestLoader manifestLoader;

    public AuthManagedRouteInitializer(
            EntityManager entityManager,
            ManagedRouteManifestLoader manifestLoader) {
        this.entityManager = entityManager;
        this.manifestLoader = manifestLoader;
    }

    @Transactional
    public void initialize(Mode mode) {
        if (mode == Mode.DISABLED) {
            return;
        }

        List<ManagedRouteManifest> manifests = manifestLoader.load();
        if (mode == Mode.VALIDATE) {
            validateExistingRoutes(manifests);
            LOGGER.info("已通过 {} 个自定义路由权限清单校验", manifests.size());
            return;
        }

        int created = 0;
        for (ManagedRouteManifest manifest : manifests) {
            SysPermission resource = findSingleByManagedKey(
                    resourceKey(manifest.resourceKey()),
                    "管理资源");
            for (ManagedRouteDefinition route : manifest.routes()) {
                created += synchronize(
                        resource.getParent(),
                        manifest.resourceKey(),
                        route);
            }
        }
        entityManager.flush();
        LOGGER.info(
                "已同步 {} 个自定义路由权限清单，新建 {} 个路由节点",
                manifests.size(),
                created);
    }

    private int synchronize(
            SysPermission parent,
            String resourceKey,
            ManagedRouteDefinition route) {
        String managedKey = ManagedRouteManifestLoader.managedKey(resourceKey, route.key());
        List<SysPermission> managedRoutes = findByManagedKey(managedKey);
        SysPermission permission;
        boolean created = false;

        if (!managedRoutes.isEmpty()) {
            permission = single(managedRoutes, "managedKey", managedKey);
            ensurePermissionAvailable(route.permission(), permission.getId());
        } else {
            List<SysPermission> legacyRoutes = findByPermission(route.permission());
            if (legacyRoutes.isEmpty()) {
                permission = new SysPermission();
                entityManager.persist(permission);
                created = true;
            } else {
                permission = single(legacyRoutes, "permission", route.permission());
                if (permission.getManagedKey() != null) {
                    throw new IllegalStateException(
                            "权限编码已由其他节点管理: " + route.permission());
                }
            }
        }

        // 自定义路由清单是这些结构字段的来源，修改 YAML 后会在下次 sync 时更新。
        permission
                .setManagedKey(managedKey)
                .setParent(parent)
                .setTitle(route.title().trim())
                .setName(route.name().trim())
                .setPath(route.path().trim())
                .setComponent(route.component().trim())
                .setPermission(route.permission().trim())
                .setMenuType(MENU)
                .setRenderMenu(Boolean.TRUE.equals(route.renderMenu()))
                .setSortNo(route.sortNo() == null ? 0 : route.sortNo())
                .setIcon(route.icon())
                .setDescription(route.description());
        if (permission.getStatus() == null) {
            permission.setStatus(true);
        }
        return created ? 1 : 0;
    }

    private void validateExistingRoutes(List<ManagedRouteManifest> manifests) {
        for (ManagedRouteManifest manifest : manifests) {
            findSingleByManagedKey(resourceKey(manifest.resourceKey()), "管理资源");
            for (ManagedRouteDefinition route : manifest.routes()) {
                String managedKey =
                        ManagedRouteManifestLoader.managedKey(
                                manifest.resourceKey(),
                                route.key());
                SysPermission permission =
                        findSingleByManagedKey(managedKey, "自定义路由");
                if (!route.permission().equals(permission.getPermission())) {
                    throw new IllegalStateException(
                            "自定义路由权限编码不一致: " + managedKey);
                }
            }
        }
    }

    private void ensurePermissionAvailable(String permissionCode, Long currentId) {
        List<SysPermission> permissions = findByPermission(permissionCode);
        boolean occupied = permissions.stream()
                .anyMatch(permission -> !permission.getId().equals(currentId));
        if (occupied) {
            throw new IllegalStateException(
                    "自定义路由权限编码已被其他节点使用: " + permissionCode);
        }
    }

    private SysPermission findSingleByManagedKey(String managedKey, String type) {
        List<SysPermission> permissions = findByManagedKey(managedKey);
        if (permissions.isEmpty()) {
            throw new IllegalStateException(type + "不存在: " + managedKey);
        }
        return single(permissions, "managedKey", managedKey);
    }

    private List<SysPermission> findByManagedKey(String managedKey) {
        return entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.managedKey = :managedKey
                        order by permission.id
                        """, SysPermission.class)
                .setParameter("managedKey", managedKey)
                .getResultList();
    }

    private List<SysPermission> findByPermission(String permissionCode) {
        return entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.permission = :permissionCode
                        order by permission.id
                        """, SysPermission.class)
                .setParameter("permissionCode", permissionCode)
                .getResultList();
    }

    private SysPermission single(
            List<SysPermission> permissions,
            String identifierName,
            String identifier) {
        if (permissions.size() > 1) {
            throw new IllegalStateException(
                    identifierName + " 存在重复记录: " + identifier);
        }
        return permissions.getFirst();
    }

    private String resourceKey(String key) {
        return "resource:" + key.trim();
    }
}
