package cool.auv.authspringbootstarter;

import cool.auv.authspringbootstarter.config.TenantContext;
import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysRole;
import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.service.SysUserService;
import cool.auv.authspringbootstarter.vm.LoginVM;
import cool.auv.authspringbootstarter.vm.SysRoleVM;
import cool.auv.authspringbootstarter.vm.SysUserUpdateVM;
import com.wusemao.relatic.engine.CrudEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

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

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void contextLoads() {
        assertThat(crudEngine).isNotNull();
    }

    @Test
    void relaticCrudWorksThroughGeneratedDependencyChain() {
        SysPermission saved = crudEngine.save(SysPermission.class, Map.of(
                "title", "Relatic dependency chain",
                "permission", "relatic:test"
        ));

        assertThat(saved.getId()).isNotNull();
        assertThat(crudEngine.findById(SysPermission.class, saved.getId()).getTitle())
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

}
