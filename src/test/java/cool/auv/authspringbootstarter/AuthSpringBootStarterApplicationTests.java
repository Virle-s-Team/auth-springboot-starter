package cool.auv.authspringbootstarter;

import cool.auv.authspringbootstarter.config.TenantContext;
import cool.auv.authspringbootstarter.config.security.PermissionInitializationProperties.Mode;
import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysRole;
import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.service.AdminAccountInitializer;
import cool.auv.authspringbootstarter.service.AuthManagedRouteInitializer;
import cool.auv.authspringbootstarter.service.AuthPermissionInitializer;
import cool.auv.authspringbootstarter.service.ManagedResourceManifest;
import cool.auv.authspringbootstarter.service.PermissionManifestLoader;
import cool.auv.authspringbootstarter.service.SysUserService;
import cool.auv.authspringbootstarter.vm.LoginVM;
import cool.auv.authspringbootstarter.vm.SysRoleVM;
import cool.auv.authspringbootstarter.vm.SysUserVM;
import cool.auv.authspringbootstarter.vm.SysUserUpdateVM;
import com.wusemao.relatic.engine.CrudEngine;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=${RELATIC_TEST_DATASOURCE_URL:jdbc:h2:mem:auth;MODE=MySQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.driver-class-name=${RELATIC_TEST_DATASOURCE_DRIVER:org.h2.Driver}",
        "spring.datasource.username=${RELATIC_TEST_DATASOURCE_USERNAME:sa}",
        "spring.datasource.password=${RELATIC_TEST_DATASOURCE_PASSWORD:}",
        "spring.jpa.hibernate.ddl-auto=${RELATIC_TEST_DDL_AUTO:create-drop}"
})
class AuthSpringBootStarterApplicationTests {

    @Autowired
    private CrudEngine crudEngine;

    @Autowired
    private SysUserService sysUserService;

    @Autowired
    private AuthPermissionInitializer authPermissionInitializer;

    @Autowired
    private AuthManagedRouteInitializer authManagedRouteInitializer;

    @Autowired
    private AdminAccountInitializer adminAccountInitializer;

    @Autowired
    private EntityManager entityManager;

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void contextLoads() {
        assertThat(crudEngine).isNotNull();
    }

    @Test
    @Transactional
    void initializesAuthMenusAndPermissionsIdempotently() {
        authPermissionInitializer.initialize();
        authPermissionInitializer.initialize();

        SysPermission systemDirectory = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.parent is null
                          and permission.name = 'system'
                          and permission.path = '/system'
                        """, SysPermission.class)
                .getSingleResult();

        assertThat(systemDirectory.getTitle()).isEqualTo("系统管理");
        assertThat(systemDirectory.getManagedKey()).isEqualTo("directory:system");
        assertThat(systemDirectory.getMenuType()).isEqualTo("DIRECTORY");
        assertThat(systemDirectory.getRenderMenu()).isTrue();

        List<Object[]> permissions = entityManager.createQuery("""
                        select permission.permission, permission.menuType
                        from SysPermission permission
                        where permission.permission like 'sys-user:%'
                           or permission.permission like 'sys-role:%'
                           or permission.permission like 'sys-permission:%'
                        order by permission.permission
                        """, Object[].class)
                .getResultList();

        assertThat(permissions).hasSize(12);
        assertThat(permissions)
                .extracting(row -> (String) row[0])
                .contains(
                        "sys-user:view",
                        "sys-user:add",
                        "sys-user:edit",
                        "sys-user:delete",
                        "sys-role:view",
                        "sys-role:add",
                        "sys-role:edit",
                        "sys-role:delete",
                        "sys-permission:view",
                        "sys-permission:add",
                        "sys-permission:edit",
                        "sys-permission:delete");

        SysPermission userPage = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.permission = 'sys-user:view'
                        """, SysPermission.class)
                .getSingleResult();
        assertThat(userPage.getParent().getId()).isEqualTo(systemDirectory.getId());
        assertThat(userPage.getManagedKey()).isEqualTo("resource:sys-user");
        assertThat(userPage.getComponent()).isEqualTo("management/sysUser/index.vue");
        assertThat(userPage.getRenderMenu()).isTrue();

        authPermissionInitializer.initialize(Mode.VALIDATE);
    }

    @Test
    @Transactional
    void initializesTopLevelMenuWithoutParentDirectory() {
        List<ManagedResourceManifest> manifests = List.of(new ManagedResourceManifest(
                1,
                "example.Dashboard",
                "dashboard",
                "工作台",
                "/dashboard",
                "Dashboard",
                "dashboard/index.vue",
                "i-heroicons-solid:rectangle-stack",
                false,
                1,
                "",
                "",
                "",
                "",
                "dashboard",
                List.of("view", "edit")));
        PermissionManifestLoader manifestLoader =
                new PermissionManifestLoader(new ObjectMapper()) {
                    @Override
                    public List<ManagedResourceManifest> load() {
                        return manifests;
                    }
                };

        new AuthPermissionInitializer(entityManager, manifestLoader).initialize();

        SysPermission dashboard = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.permission = 'dashboard:view'
                        """, SysPermission.class)
                .getSingleResult();
        assertThat(dashboard.getParent()).isNull();
        assertThat(dashboard.getTitle()).isEqualTo("工作台");
        assertThat(dashboard.getRenderMenu()).isFalse();

        Long emptyDirectories = entityManager.createQuery("""
                        select count(permission)
                        from SysPermission permission
                        where permission.menuType = 'DIRECTORY'
                          and (permission.name is null or permission.name = '')
                        """, Long.class)
                .getSingleResult();
        assertThat(emptyDirectories).isZero();
    }

    @Test
    @Transactional
    void initializesCustomQuotationDetailRouteIdempotently() {
        authManagedRouteInitializer.initialize(Mode.SYNC);
        authManagedRouteInitializer.initialize(Mode.SYNC);

        SysPermission detail = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.managedKey = 'route:quotation:detail'
                        """, SysPermission.class)
                .getSingleResult();

        assertThat(detail.getTitle()).isEqualTo("报价详情");
        assertThat(detail.getName()).isEqualTo("QuotationDetail");
        assertThat(detail.getPath()).isEqualTo("/quotations/:id");
        assertThat(detail.getComponent())
                .isEqualTo("management/quotation/editor.vue");
        assertThat(detail.getPermission()).isEqualTo("quotation:detail");
        assertThat(detail.getMenuType()).isEqualTo("MENU");
        assertThat(detail.getRenderMenu()).isFalse();
        assertThat(detail.getSortNo()).isEqualTo(20);
        assertThat(detail.getStatus()).isTrue();
        assertThat(detail.getParent().getManagedKey())
                .isEqualTo("directory:business");

        SysPermission quotation = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.managedKey = 'resource:quotation'
                        """, SysPermission.class)
                .getSingleResult();
        assertThat(detail.getParent().getId())
                .isEqualTo(quotation.getParent().getId());

        Long routeCount = entityManager.createQuery("""
                        select count(permission)
                        from SysPermission permission
                        where permission.managedKey = 'route:quotation:detail'
                        """, Long.class)
                .getSingleResult();
        assertThat(routeCount).isOne();

        Long originalId = detail.getId();
        detail.setManagedKey(null);
        entityManager.flush();
        authManagedRouteInitializer.initialize(Mode.SYNC);
        entityManager.clear();

        SysPermission adopted = entityManager.createQuery("""
                        select permission
                        from SysPermission permission
                        where permission.managedKey = 'route:quotation:detail'
                        """, SysPermission.class)
                .getSingleResult();
        assertThat(adopted.getId()).isEqualTo(originalId);

        authManagedRouteInitializer.initialize(Mode.VALIDATE);
    }

    @Test
    @Transactional
    void initializesAdminUserRoleAndAssignsAllPermissionsIdempotently() {
        SysUser admin = entityManager.createQuery("""
                        select user
                        from SysUser user
                        where user.username = 'admin'
                        """, SysUser.class)
                .getSingleResult();
        String originalPassword = admin.getPassword();

        SysPermission additionalPermission = new SysPermission()
                .setTitle("Additional permission")
                .setPermission("additional:view")
                .setStatus(true);
        entityManager.persist(additionalPermission);

        adminAccountInitializer.initialize();
        adminAccountInitializer.initialize();

        SysRole adminRole = entityManager.createQuery("""
                        select role
                        from SysRole role
                        where role.code = 'ADMIN'
                        """, SysRole.class)
                .getSingleResult();

        assertThat(adminRole.getIsSuperAdmin()).isTrue();
        assertThat(adminRole.getPermissionSet())
                .extracting(SysPermission::getPermission)
                .contains(
                        "sys-user:view",
                        "sys-role:view",
                        "sys-permission:view",
                        "additional:view");
        assertThat(admin.getRoleSet())
                .extracting(SysRole::getCode)
                .containsExactly("ADMIN");
        assertThat(admin.getPassword()).isEqualTo(originalPassword);
        assertThat(new BCryptPasswordEncoder().matches("123456", admin.getPassword()))
                .isTrue();

        Long userCount = entityManager.createQuery("""
                        select count(user)
                        from SysUser user
                        where user.username = 'admin'
                        """, Long.class)
                .getSingleResult();
        Long roleCount = entityManager.createQuery("""
                        select count(role)
                        from SysRole role
                        where role.code = 'ADMIN'
                        """, Long.class)
                .getSingleResult();
        assertThat(userCount).isOne();
        assertThat(roleCount).isOne();
    }

    @Test
    @Transactional
    void superAdminDynamicallyReceivesAllEnabledPermissions() throws Exception {
        TenantContext.setTenantId("super-admin-tenant");

        SysRole role = crudEngine.save(SysRole.class, Map.of(
                "name", "Super administrator",
                "code", "SUPER_ADMIN",
                "isSuperAdmin", true
        ));

        SysRoleVM roleVM = new SysRoleVM();
        roleVM.setId(role.getId());

        SysUserUpdateVM userVM = new SysUserUpdateVM();
        userVM.setUsername("super-admin");
        userVM.setPassword("secret-123");
        userVM.setRoleSet(Set.of(roleVM));
        sysUserService.save(userVM);

        SysUser saved = crudEngine.findOne(SysUser.class,
                        (root, query, cb) -> cb.equal(root.get("username"), "super-admin"))
                .orElseThrow();

        assertThat(sysUserService.getEffectivePermissions(saved))
                .extracting(SysPermission::getPermission)
                .contains(
                        "sys-user:view",
                        "sys-role:view",
                        "sys-permission:view");
    }

    @Test
    void relaticCrudWorksThroughGeneratedDependencyChain() {
        SysPermission saved = crudEngine.save(SysPermission.class, Map.of(
                "title", "Relatic dependency chain",
                "permission", "relatic:test"
        ));

        assertThat(saved.getId()).isNotNull();
        assertThat(crudEngine.findById(SysPermission.class, saved.getId()).orElseThrow().getTitle())
                .isEqualTo("Relatic dependency chain");
        crudEngine.deleteById(SysPermission.class, saved.getId());
    }

    @Test
    @Transactional
    void sysUserSaveUsesRelaticAndPersistsSetRoles() throws Exception {
        TenantContext.setTenantId("test-tenant");

        SysRole role = crudEngine.save(SysRole.class, Map.of(
                "name", "Relatic role",
                "code", "RELATIC_TEST"
        ));

        SysRoleVM roleVM = new SysRoleVM();
        roleVM.setId(role.getId());

        SysUserUpdateVM userVM = new SysUserUpdateVM();
        userVM.setUsername("relatic-user");
        userVM.setRealName("Relatic User");
        userVM.setPassword("secret-123");
        userVM.setRoleSet(Set.of(roleVM));

        sysUserService.save(userVM);

        SysUser saved = crudEngine.findOne(SysUser.class,
                        (root, query, cb) -> cb.equal(root.get("username"), "relatic-user"))
                .orElseThrow();
        assertThat(saved.getRoleSet())
                .extracting(SysRole::getId)
                .containsExactly(role.getId());

        LoginVM login = new LoginVM();
        login.setUsername("relatic-user");
        login.setPassword("secret-123");
        assertThat(sysUserService.login(login)).isNotBlank();
    }

    @Test
    @Transactional
    void genericSaveAssignsEncodedDefaultPassword() throws Exception {
        TenantContext.setTenantId("test-tenant");

        SysUserVM userVM = new SysUserVM();
        userVM.setUsername("default-password-user");
        userVM.setRealName("Default Password User");

        sysUserService.save(userVM);

        SysUser saved = crudEngine.findOne(SysUser.class,
                        (root, query, cb) -> cb.equal(root.get("username"), "default-password-user"))
                .orElseThrow();
        assertThat(saved.getPassword()).isNotEqualTo("123456");
        assertThat(new BCryptPasswordEncoder().matches("123456", saved.getPassword())).isTrue();

        LoginVM login = new LoginVM();
        login.setUsername("default-password-user");
        login.setPassword("123456");
        assertThat(sysUserService.login(login)).isNotBlank();
    }

}
