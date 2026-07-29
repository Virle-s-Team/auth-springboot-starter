package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.entity.SysPermission;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 幂等创建 auth starter 自身的菜单和 CRUD 权限。
 *
 * <p>已有权限会被复用，只补充空字段，不覆盖宿主项目对标题、图标、路由等字段的定制。</p>
 */
public class AuthPermissionInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthPermissionInitializer.class);

    private static final String DIRECTORY = "DIRECTORY";
    private static final String MENU = "MENU";
    private static final String BUTTON = "BUTTON";

    private static final List<FeaturePermission> FEATURES = List.of(
            new FeaturePermission(
                    "用户管理",
                    "SysUser",
                    "/sys-user",
                    "management/sysUser/index.vue",
                    "sys-user",
                    "i-heroicons-solid:user",
                    10
            ),
            new FeaturePermission(
                    "角色管理",
                    "SysRole",
                    "/sys-role",
                    "management/sysRole/index.vue",
                    "sys-role",
                    "i-heroicons-solid:key",
                    20
            ),
            new FeaturePermission(
                    "权限管理",
                    "SysPermission",
                    "/sys-permission",
                    "management/sysPermission/index.vue",
                    "sys-permission",
                    "i-heroicons-solid:shield-check",
                    30
            )
    );

    private final EntityManager entityManager;

    public AuthPermissionInitializer(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * 创建系统管理目录以及用户、角色、权限管理所需的 view/add/edit/delete 权限。
     */
    @Transactional
    public void initialize() {
        int before = countStarterPermissions();
        SysPermission systemDirectory = getOrCreateSystemDirectory();

        for (FeaturePermission feature : FEATURES) {
            SysPermission page = getOrCreatePermission(
                    feature.prefix() + ":view",
                    permission -> applyPageDefaults(permission, feature, systemDirectory));
            createOperationPermission(feature, page, "add", "新增", 10);
            createOperationPermission(feature, page, "edit", "编辑", 20);
            createOperationPermission(feature, page, "delete", "删除", 30);
        }

        entityManager.flush();
        int created = countStarterPermissions() - before;
        if (created > 0) {
            LOGGER.info("已自动创建 {} 个 auth 权限节点，系统管理目录已就绪", created);
        }
    }

    private SysPermission getOrCreateSystemDirectory() {
        List<SysPermission> directories = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.parent is null
                          and permission.menuType = :menuType
                          and (permission.name = :name or permission.path = :path)
                        order by permission.id
                        """, SysPermission.class)
                .setParameter("menuType", DIRECTORY)
                .setParameter("name", "system")
                .setParameter("path", "/system")
                .setMaxResults(1)
                .getResultList();

        SysPermission directory;
        if (directories.isEmpty()) {
            directory = new SysPermission();
            entityManager.persist(directory);
        } else {
            directory = directories.getFirst();
        }

        setIfNull(directory::getTitle, directory::setTitle, "系统管理");
        setIfNull(directory::getName, directory::setName, "system");
        setIfNull(directory::getPath, directory::setPath, "/system");
        setIfNull(directory::getMenuType, directory::setMenuType, DIRECTORY);
        setIfNull(directory::getRenderMenu, directory::setRenderMenu, true);
        setIfNull(directory::getSortNo, directory::setSortNo, 900);
        setIfNull(directory::getStatus, directory::setStatus, true);
        setIfNull(
                directory::getIcon,
                directory::setIcon,
                "i-heroicons-solid:menu-alt-1");
        return directory;
    }

    private void applyPageDefaults(
            SysPermission permission,
            FeaturePermission feature,
            SysPermission systemDirectory) {
        setIfNull(permission::getParent, permission::setParent, systemDirectory);
        setIfNull(permission::getTitle, permission::setTitle, feature.title());
        setIfNull(permission::getName, permission::setName, feature.name());
        setIfNull(permission::getPath, permission::setPath, feature.path());
        setIfNull(permission::getComponent, permission::setComponent, feature.component());
        setIfNull(permission::getMenuType, permission::setMenuType, MENU);
        setIfNull(permission::getRenderMenu, permission::setRenderMenu, true);
        setIfNull(permission::getSortNo, permission::setSortNo, feature.sortNo());
        setIfNull(permission::getStatus, permission::setStatus, true);
        setIfNull(permission::getIcon, permission::setIcon, feature.icon());
    }

    private void createOperationPermission(
            FeaturePermission feature,
            SysPermission page,
            String operation,
            String operationTitle,
            int sortNo) {
        getOrCreatePermission(feature.prefix() + ":" + operation, permission -> {
            setIfNull(permission::getParent, permission::setParent, page);
            setIfNull(
                    permission::getTitle,
                    permission::setTitle,
                    operationTitle + feature.title());
            setIfNull(permission::getMenuType, permission::setMenuType, BUTTON);
            setIfNull(permission::getRenderMenu, permission::setRenderMenu, false);
            setIfNull(permission::getSortNo, permission::setSortNo, sortNo);
            setIfNull(permission::getStatus, permission::setStatus, true);
        });
    }

    private SysPermission getOrCreatePermission(
            String permissionCode,
            Consumer<SysPermission> defaults) {
        List<SysPermission> permissions = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.permission = :permissionCode
                        order by permission.id
                        """, SysPermission.class)
                .setParameter("permissionCode", permissionCode)
                .setMaxResults(1)
                .getResultList();

        SysPermission permission;
        if (permissions.isEmpty()) {
            permission = new SysPermission().setPermission(permissionCode);
            entityManager.persist(permission);
        } else {
            permission = permissions.getFirst();
        }
        defaults.accept(permission);
        return permission;
    }

    private int countStarterPermissions() {
        Long count = entityManager.createQuery("""
                        select count(permission)
                        from SysPermission permission
                        where permission.permission like 'sys-user:%'
                           or permission.permission like 'sys-role:%'
                           or permission.permission like 'sys-permission:%'
                        """, Long.class)
                .getSingleResult();
        return count.intValue();
    }

    private <T> void setIfNull(
            java.util.function.Supplier<T> getter,
            Consumer<T> setter,
            T value) {
        if (Objects.isNull(getter.get())) {
            setter.accept(value);
        }
    }

    private record FeaturePermission(
            String title,
            String name,
            String path,
            String component,
            String prefix,
            String icon,
            int sortNo) {
    }
}
