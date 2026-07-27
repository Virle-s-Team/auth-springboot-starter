package cool.auv.authspringbootstarter.controller;

import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.service.SysUserService;
import cool.auv.authspringbootstarter.vm.SysRoleVM;
import cool.auv.authspringbootstarter.vm.SysUserVM;
import cool.auv.authspringbootstarter.vm.request.SysUserRequest;
import cool.auv.codegeneratorjpa.core.base.AbstractAuthorizedCrudController;
import cool.auv.codegeneratorjpa.core.base.CustomControllerMarker;
import cool.auv.codegeneratorjpa.core.utils.ResponseUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/sys-user")
@Tag(
        name = "用户管理"
)
public class SysUserController extends AbstractAuthorizedCrudController<SysUser, Long, SysUserRequest, SysUserVM> implements CustomControllerMarker<SysUser> {

    @Autowired
    private SysUserService sysUserService;

    @Override
    public String getPermissionPrefix() {
        return "sys-user";
    }

    @PutMapping("/{userId}/assign-role/{roleId}")
    @PreAuthorize("hasAuthority('sys-user:edit')")
    public ResponseEntity<Void> assignRoleToUser(@PathVariable(name = "userId") Long userId, @PathVariable(name = "roleId") Long roleId) {
        sysUserService.assignRoleToUser(userId, roleId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{userId}/remove-role/{roleId}")
    @PreAuthorize("hasAuthority('sys-user:edit')")
    public ResponseEntity<Void> removeRoleFromUser(@PathVariable(name = "userId") Long userId, @PathVariable(name = "roleId") Long roleId) {
        sysUserService.removeRoleFromUser(userId, roleId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{userId}/assign-permission/{permissionId}")
    @PreAuthorize("hasAuthority('sys-user:edit')")
    public ResponseEntity<Void> assignPermissionToUser(@PathVariable(name = "userId") Long userId, @PathVariable(name = "permissionId") Long permissionId) {
        sysUserService.assignPermissionToRole(userId, permissionId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{userId}/remove-permission/{permissionId}")
    @PreAuthorize("hasAuthority('sys-user:edit')")
    public ResponseEntity<Void> removePermissionFromUser(@PathVariable(name = "userId") Long userId, @PathVariable(name = "permissionId") Long permissionId) {
        sysUserService.removePermissionFromRole(userId, permissionId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{userId}/get-role")
    @PreAuthorize("hasAuthority('sys-user:view')")
    public ResponseEntity<Set<SysRoleVM>> getRole(@PathVariable(name = "userId") Long userId) {
        Optional<Set<SysRoleVM>> roleSet = sysUserService.getRole(userId);
        return ResponseUtil.wrapOrNotFound(roleSet);
    }

    @PutMapping("/{userId}/reset-password")
    @PreAuthorize("hasAuthority('sys-user:edit')")
    public ResponseEntity<Void> resetPassword(@PathVariable(name = "userId") Long userId) {
        sysUserService.resetPassword(userId);
        return ResponseEntity.ok().build();
    }

}
