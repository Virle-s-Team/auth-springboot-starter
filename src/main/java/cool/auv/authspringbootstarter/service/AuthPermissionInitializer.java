package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.config.security.PermissionInitializationProperties.Mode;
import cool.auv.authspringbootstarter.entity.SysPermission;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 根据编译期权限清单校验或同步菜单和 CRUD 权限。
 */
public class AuthPermissionInitializer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AuthPermissionInitializer.class);

    private static final String DIRECTORY = "DIRECTORY";
    private static final String MENU = "MENU";
    private static final String BUTTON = "BUTTON";

    private final EntityManager entityManager;
    private final PermissionManifestLoader manifestLoader;

    public AuthPermissionInitializer(
            EntityManager entityManager,
            PermissionManifestLoader manifestLoader) {
        this.entityManager = entityManager;
        this.manifestLoader = manifestLoader;
    }

    @Transactional
    public void initialize() {
        initialize(Mode.SYNC);
    }

    /**
     * 按配置模式处理当前应用及所有依赖提供的权限清单。
     */
    @Transactional
    public void initialize(Mode mode) {
        if (mode == Mode.DISABLED) {
            return;
        }

        List<ManagedResourceManifest> manifests = manifestLoader.load();
        if (mode == Mode.VALIDATE) {
            validateExistingPermissions(manifests);
            LOGGER.info("已通过 {} 个管理资源的权限清单校验", manifests.size());
            return;
        }

        int created = 0;
        for (ManagedResourceManifest manifest : manifests) {
            created += synchronize(manifest);
        }
        entityManager.flush();
        LOGGER.info(
                "已同步 {} 个管理资源权限清单，新建 {} 个菜单/权限节点",
                manifests.size(),
                created);
    }

    private int synchronize(ManagedResourceManifest manifest) {
        CreationResult directory = StringUtils.hasText(manifest.parentKey())
                ? getOrCreateDirectory(manifest)
                : new CreationResult(null, 0);
        CreationResult page = getOrCreateByPermission(
                manifest.permissionPrefix() + ":view");

        SysPermission pagePermission = page.permission();
        setIfNull(
                pagePermission::getManagedKey,
                pagePermission::setManagedKey,
                resourceKey(manifest.key()));
        if (directory.permission() != null) {
            setIfNull(
                    pagePermission::getParent,
                    pagePermission::setParent,
                    directory.permission());
        }
        setIfNull(pagePermission::getTitle, pagePermission::setTitle, manifest.title());
        setIfNull(pagePermission::getName, pagePermission::setName, manifest.name());
        setIfNull(pagePermission::getPath, pagePermission::setPath, manifest.path());
        setIfNull(
                pagePermission::getComponent,
                pagePermission::setComponent,
                manifest.component());
        setIfNull(pagePermission::getMenuType, pagePermission::setMenuType, MENU);
        setIfNull(
                pagePermission::getRenderMenu,
                pagePermission::setRenderMenu,
                !Boolean.FALSE.equals(manifest.renderMenu()));
        setIfNull(pagePermission::getSortNo, pagePermission::setSortNo, manifest.sortNo());
        setIfNull(pagePermission::getStatus, pagePermission::setStatus, true);
        setIfNull(pagePermission::getIcon, pagePermission::setIcon, manifest.icon());

        int created = directory.created() + page.created();
        List<String> operations = manifest.operations() == null
                ? List.of()
                : manifest.operations();
        int operationSort = 10;
        for (String operation : operations) {
            if ("view".equals(operation)) {
                continue;
            }
            CreationResult operationResult = getOrCreateByPermission(
                    manifest.permissionPrefix() + ":" + operation);
            SysPermission operationPermission = operationResult.permission();
            setIfNull(
                    operationPermission::getManagedKey,
                    operationPermission::setManagedKey,
                    permissionKey(manifest.permissionPrefix() + ":" + operation));
            setIfNull(
                    operationPermission::getParent,
                    operationPermission::setParent,
                    pagePermission);
            setIfNull(
                    operationPermission::getTitle,
                    operationPermission::setTitle,
                    operationTitle(operation, manifest.title()));
            setIfNull(
                    operationPermission::getMenuType,
                    operationPermission::setMenuType,
                    BUTTON);
            setIfNull(
                    operationPermission::getRenderMenu,
                    operationPermission::setRenderMenu,
                    false);
            setIfNull(
                    operationPermission::getSortNo,
                    operationPermission::setSortNo,
                    operationSort);
            setIfNull(operationPermission::getStatus, operationPermission::setStatus, true);
            operationSort += 10;
            created += operationResult.created();
        }
        return created;
    }

    private CreationResult getOrCreateDirectory(ManagedResourceManifest manifest) {
        String managedKey = directoryKey(manifest.parentKey());
        List<SysPermission> byManagedKey = findByManagedKey(managedKey);
        SysPermission directory;
        boolean created = false;
        if (!byManagedKey.isEmpty()) {
            directory = single(byManagedKey, "managedKey", managedKey);
        } else {
            List<SysPermission> legacyDirectories = entityManager.createQuery("""
                            select permission
                            from SysPermission permission
                            where permission.parent is null
                              and permission.menuType = :menuType
                              and (permission.name = :name or permission.path = :path)
                            order by permission.id
                            """, SysPermission.class)
                    .setParameter("menuType", DIRECTORY)
                    .setParameter("name", manifest.parentKey())
                    .setParameter("path", manifest.parentPath())
                    .getResultList();
            if (legacyDirectories.isEmpty()) {
                directory = new SysPermission();
                entityManager.persist(directory);
                created = true;
            } else {
                directory = single(
                        legacyDirectories,
                        "directory",
                        manifest.parentKey());
            }
        }

        setIfNull(directory::getManagedKey, directory::setManagedKey, managedKey);
        setIfNull(directory::getTitle, directory::setTitle, manifest.parentTitle());
        setIfNull(directory::getName, directory::setName, manifest.parentKey());
        setIfNull(directory::getPath, directory::setPath, manifest.parentPath());
        setIfNull(directory::getMenuType, directory::setMenuType, DIRECTORY);
        setIfNull(directory::getRenderMenu, directory::setRenderMenu, true);
        setIfNull(directory::getSortNo, directory::setSortNo, 900);
        setIfNull(directory::getStatus, directory::setStatus, true);
        setIfNull(directory::getIcon, directory::setIcon, manifest.parentIcon());
        return new CreationResult(directory, created ? 1 : 0);
    }

    private CreationResult getOrCreateByPermission(String permissionCode) {
        List<SysPermission> permissions = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.permission = :permissionCode
                        order by permission.id
                        """, SysPermission.class)
                .setParameter("permissionCode", permissionCode)
                .getResultList();

        if (!permissions.isEmpty()) {
            return new CreationResult(
                    single(permissions, "permission", permissionCode),
                    0);
        }
        SysPermission permission = new SysPermission().setPermission(permissionCode);
        entityManager.persist(permission);
        return new CreationResult(permission, 1);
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

    private void validateExistingPermissions(List<ManagedResourceManifest> manifests) {
        List<String> missing = new ArrayList<>();
        for (ManagedResourceManifest manifest : manifests) {
            if (StringUtils.hasText(manifest.parentKey())
                    && findByManagedKey(directoryKey(manifest.parentKey())).isEmpty()) {
                missing.add(directoryKey(manifest.parentKey()));
            }
            validatePermission(manifest.permissionPrefix() + ":view", missing);
            if (manifest.operations() != null) {
                manifest.operations().stream()
                        .filter(operation -> !"view".equals(operation))
                        .forEach(operation -> validatePermission(
                                manifest.permissionPrefix() + ":" + operation,
                                missing));
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("数据库缺少权限清单节点: " + missing);
        }
    }

    private void validatePermission(String permissionCode, List<String> missing) {
        Long count = entityManager.createQuery("""
                        select count(permission)
                        from SysPermission permission
                        where permission.permission = :permissionCode
                        """, Long.class)
                .setParameter("permissionCode", permissionCode)
                .getSingleResult();
        if (count == 0) {
            missing.add(permissionCode);
        } else if (count > 1) {
            throw new IllegalStateException("权限编码存在重复记录: " + permissionCode);
        }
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

    private String operationTitle(String operation, String resourceTitle) {
        return switch (operation) {
            case "add" -> "新增" + resourceTitle;
            case "edit" -> "编辑" + resourceTitle;
            case "delete" -> "删除" + resourceTitle;
            default -> operation + " " + resourceTitle;
        };
    }

    private String directoryKey(String key) {
        return "directory:" + key;
    }

    private String resourceKey(String key) {
        return "resource:" + key;
    }

    private String permissionKey(String permission) {
        return "permission:" + permission;
    }

    private <T> void setIfNull(Supplier<T> getter, Consumer<T> setter, T value) {
        if (Objects.isNull(getter.get())) {
            setter.accept(value);
        }
    }

    private record CreationResult(SysPermission permission, int created) {
    }
}
