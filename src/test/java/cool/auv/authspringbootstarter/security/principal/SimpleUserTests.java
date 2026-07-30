package cool.auv.authspringbootstarter.security.principal;

import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysRole;
import cool.auv.authspringbootstarter.entity.SysUser;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SimpleUserTests {

    @Test
    void aggregatesOnlyEnabledDirectAndRolePermissions() {
        SysPermission directEnabled = permission(1L, "allocation:view", true);
        SysPermission directDisabled = permission(2L, "allocation:delete", false);
        SysPermission roleEnabled = permission(3L, "allocation:add", true);
        SysPermission roleDisabled = permission(4L, "allocation:edit", false);

        SysRole role = new SysRole()
                .setId(1L)
                .setCode("ALLOCATION_MANAGER")
                .setPermissionSet(Set.of(roleEnabled, roleDisabled));
        SysUser user = new SysUser()
                .setId(1L)
                .setUsername("tester")
                .setPermissionSet(Set.of(directEnabled, directDisabled))
                .setRoleSet(Set.of(role));

        SimpleUser simpleUser = SimpleUser.fromSysUser(user);

        assertThat(simpleUser.getPermissions())
                .containsExactlyInAnyOrder("allocation:view", "allocation:add");
        assertThat(simpleUser.getRoles())
                .containsExactly("ALLOCATION_MANAGER");
    }

    @Test
    void ignoresBlankPermissionCodesWhenCreatingAuthorities() {
        SysUser user = new SysUser()
                .setPermissionSet(Set.of(permission(5L, "   ", true)))
                .setRoleSet(Set.of());

        SimpleUser simpleUser = SimpleUser.fromSysUser(user);

        assertThat(simpleUser.getPermissions()).isEmpty();
        assertThat(simpleUser.getAuthorities()).isEmpty();
    }

    private SysPermission permission(Long id, String code, Boolean status) {
        return new SysPermission()
                .setId(id)
                .setPermission(code)
                .setStatus(status);
    }
}
