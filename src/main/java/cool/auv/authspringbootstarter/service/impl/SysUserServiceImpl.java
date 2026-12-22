package cool.auv.authspringbootstarter.service.impl;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import cool.auv.authspringbootstarter.config.security.jwt.TokenProvider;
import cool.auv.authspringbootstarter.constant.AuthoritiesConstants;
import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysRole;
import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.security.principal.SimpleUser;
import cool.auv.authspringbootstarter.service.SysUserService;
import cool.auv.authspringbootstarter.utils.SecurityContextUtil;
import cool.auv.authspringbootstarter.vm.*;
import cool.auv.authspringbootstarter.vm.request.SysUserRequest;
import cool.auv.codegeneratorjpa.core.base.AbstractAutoService;
import cool.auv.codegeneratorjpa.core.base.BaseAutoMapstruct;
import cool.auv.codegeneratorjpa.core.base.CustomServiceMarker;
import cool.auv.codegeneratorjpa.core.exception.AppException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SysUserServiceImpl extends AbstractAutoService<SysUser, Long, SysUserRequest, SysUserVM> implements SysUserService, CustomServiceMarker<SysUser> {

    @PersistenceContext
    private EntityManager entityManager;

    @Lazy
    @Autowired
    private TokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BaseAutoMapstruct<SysRole, SysRoleVM> baseSysRoleMapstruct;

    @Value("${app.reset-password:123456}")
    private String resetPassword;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public String login(LoginVM loginVM) {
        String username = loginVM.getUsername();
        String password = loginVM.getPassword();

        SysUser user = crud.findOne((root, query, cb) -> cb.equal(root.get("username"), username))
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new AuthenticationServiceException("用户名或密码错误");
        }

        // 生成token
        Map<String, Object> claims = new HashMap<>();
        claims.put(AuthoritiesConstants.LOGIN_ACCOUNT_NAME, user.getUsername());
        claims.put(AuthoritiesConstants.LOGIN_ACCOUNT_TENANT_ID, user.getTenantId());
        claims.put(AuthoritiesConstants.LOGIN_ACCOUNT_ID, user.getId());
        return tokenProvider.createJWT(claims);
    }

    @Override
    @Transactional
    public void assignRoleToUser(Long userId, Long roleId) {
        SysUser user = entityManager.getReference(SysUser.class, userId);
        SysRole role = entityManager.getReference(SysRole.class, roleId);
        user.getRoleSet().add(role);
    }

    @Override
    @Transactional
    public void removeRoleFromUser(Long userId, Long roleId) {
        SysUser user = entityManager.getReference(SysUser.class, userId);
        SysRole role = entityManager.getReference(SysRole.class, roleId);
        user.getRoleSet().remove(role);
    }

    @Override
    @Transactional
    public void assignPermissionToRole(Long userId, Long permissionId) {
        SysUser user = entityManager.getReference(SysUser.class, userId);
        SysPermission permission = entityManager.getReference(SysPermission.class, permissionId);
        user.getPermissionSet().add(permission);
    }

    @Override
    @Transactional
    public void removePermissionFromRole(Long userId, Long permissionId) {
        SysUser user = entityManager.getReference(SysUser.class, userId);
        SysPermission permission = entityManager.getReference(SysPermission.class, permissionId);
        user.getPermissionSet().remove(permission);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Set<SysRoleVM>> getRole(Long userId) {
        return crud.findById(userId).map(user -> user.getRoleSet().stream().map(baseSysRoleMapstruct::entityToVM).collect(Collectors.toSet()));
    }

    @Override
    @Transactional(readOnly = true)
    public SysUser loadUserWithAuthorities(Long userId) {
        SysUser sysUser = crud.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        sysUser.getAllPermission(); // 触发懒加载，加载所有权限和角色
        return sysUser;
    }

    /**
     * 超级管理员动态拥有所有有效权限，普通用户仍按直接授权和角色授权聚合。
     */
    @Override
    @Transactional(readOnly = true)
    public Set<SysPermission> getEffectivePermissions(SysUser user) {
        boolean superAdmin = user.getRoleSet().stream()
                .anyMatch(role -> Boolean.TRUE.equals(role.getIsSuperAdmin()));
        if (superAdmin) {
            return new LinkedHashSet<>(entityManager.createQuery("""
                            select permission
                            from SysPermission permission
                            where permission.status is null
                               or permission.status = true
                            order by permission.id
                            """, SysPermission.class)
                    .getResultList());
        }
        return user.getAllPermission().stream()
                .filter(permission -> !Boolean.FALSE.equals(permission.getStatus()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Set<SysPermissionTreeVM>> getCurrentUserPermission() {
        // 获取当前用户 ID
        Long userId = SecurityContextUtil.getCurrentUser()
                .map(SimpleUser::getUserId)
                .orElseThrow(() -> new AppException("获取当前登录用户失败"));

        // 重新查询用户以获取完整的权限实体对象
        SysUser currentUser = crud.findById(userId)
                .orElseThrow(() -> new AppException("用户不存在"));

        // 构建树状结构
        Set<SysPermission> allPermission = getEffectivePermissions(currentUser);
        // 过滤出顶级权限
        Set<SysPermission> topPermission = allPermission.stream().filter(permission -> permission.getParent() == null).collect(Collectors.toSet());

        return Optional.of(topPermission.stream().map(permission -> {
            // 根据当前的permission获取子permission
            Set<SysPermission> children = allPermission.stream().filter(item -> item.getParent() != null && permission.getId().equals(item.getParent().getId())).collect(Collectors.toSet());
            // 构建vm
            return new SysPermissionTreeVM().setPermission(permission).setChildren(children);
        }).collect(Collectors.toSet()));

    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Set<MenuVM>> getCurrentUserMenu() {
        // 获取当前用户 ID
        Long userId = SecurityContextUtil.getCurrentUser()
                .map(SimpleUser::getUserId)
                .orElseThrow(() -> new AppException("获取当前登录用户失败"));

        // 重新查询用户以获取完整的权限实体对象
        SysUser currentUser = crud.findById(userId)
                .orElseThrow(() -> new AppException("用户不存在"));

        // 获取所有权限并筛选出菜单类型
        Set<SysPermission> allPermission = getEffectivePermissions(currentUser);
        List<SysPermission> menuPermissions = allPermission.stream()
                .filter(permission -> Boolean.TRUE.equals(permission.getRenderMenu())) // 只显示 renderMenu=true 的
                .sorted(Comparator.comparing(SysPermission::getSortNo, Comparator.nullsLast(Integer::compareTo)))
                .toList();

        // 构建树状结构（递归）
        Set<MenuVM> menuTree = buildMenuTree(menuPermissions, null);

        return Optional.of(menuTree);
    }

    /**
     * 递归构建菜单树
     *
     * @param allMenus 所有菜单列表（已排序）
     * @param parentId 父菜单ID（null 表示顶级菜单）
     * @return 菜单树
     */
    private Set<MenuVM> buildMenuTree(List<SysPermission> allMenus, Long parentId) {
        return allMenus.stream()
                .filter(menu -> {
                    // 判断是否为指定父级的子菜单
                    if (parentId == null) {
                        return menu.getParent() == null;
                    } else {
                        return menu.getParent() != null && parentId.equals(menu.getParent().getId());
                    }
                })
                .map(menu -> {
                    // 递归构建子菜单
                    Set<MenuVM> children = buildMenuTree(allMenus, menu.getId());

                    return new MenuVM()
                            .setId(menu.getId())
                            .setParentId(menu.getParent() != null ? menu.getParent().getId() : null)
                            .setTitle(menu.getTitle())
                            .setName(menu.getName())
                            .setPath(menu.getPath())
                            .setComponent(menu.getComponent())
                            .setIcon(menu.getIcon())
                            .setBadge(menu.getBadge())
                            .setLink(menu.getLink())
                            .setTarget(menu.getTarget())
                            .setHidden(!menu.getRenderMenu())
                            .setSortNo(menu.getSortNo())
                            .setChildren(children.isEmpty() ? null : children)
                            .setMeta(MenuVM.Meta.from(
                                    menu.getTitle(),
                                    menu.getIcon(),
                                    !menu.getRenderMenu(),
                                    menu.getSortNo()
                            ));
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }


    @Override
    @Transactional
    public void save(SysUserUpdateVM sysUserVM) {
        Map<String, Object> data = objectMapper.convertValue(
                sysUserVM, new TypeReference<Map<String, Object>>() {});

        String password = StringUtils.isNotEmpty(sysUserVM.getPassword())
                ? sysUserVM.getPassword()
                : resetPassword;
        data.put("password", passwordEncoder.encode(password));

        crud.save(data);
    }

    /**
     * 通用 CRUD 新增接口（POST /api/v1/sys-user）走的是 SysUserVM，
     * 其中不包含 password 字段，因此这里统一补齐加密后的初始密码。
     */
    @Override
    @Transactional
    public SysUserVM save(SysUserVM sysUserVM) {
        Map<String, Object> data = objectMapper.convertValue(
                sysUserVM, new TypeReference<Map<String, Object>>() {});

        String password = sysUserVM instanceof SysUserUpdateVM updateVM
                && StringUtils.isNotEmpty(updateVM.getPassword())
                ? updateVM.getPassword()
                : resetPassword;
        data.put("password", passwordEncoder.encode(password));

        SysUser saved = crud.save(data);
        return mapstruct.entityToVM(saved);
    }

    @Override
    @Transactional
    public void update(SysUserUpdateVM sysUserVM) {
        crud.findById(sysUserVM.getId()).ifPresent(sysUser -> {
            // 只在提供新密码时更新
            if (StringUtils.isNotEmpty(sysUserVM.getPassword())) {
                sysUser.setPassword(passwordEncoder.encode(sysUserVM.getPassword()));
            }
//            sysUserUpdateVMMapstruct.updateEntityFromVM(sysUserVM, sysUser);
        });
    }

    @Override
    @Transactional
    public void resetPassword(Long userId) {
        crud.findById(userId).ifPresent(sysUser -> {
            sysUser.setPassword(passwordEncoder.encode(resetPassword));
        });
    }

    @Override
    @Transactional
    public void updatePassword(String oldPassword, String newPassword) throws AppException {
        // 获取当前用户 ID
        Long userId = SecurityContextUtil.getCurrentUser()
                .map(SimpleUser::getUserId)
                .orElseThrow(() -> new AppException("当前用户信息获取失败"));

        // 查询用户实体
        SysUser sysUser = crud.findById(userId)
                .orElseThrow(() -> new AppException("用户不存在"));

        if (!passwordEncoder.matches(oldPassword, sysUser.getPassword())) {
            throw new AppException("旧密码错误");
        }

        sysUser.setPassword(passwordEncoder.encode(newPassword));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Set<SysRoleVM>> getCurrentUserRole() {
        // 获取当前用户 ID
        Long userId = SecurityContextUtil.getCurrentUser()
                .map(SimpleUser::getUserId)
                .orElseThrow(() -> new AppException("获取当前登录用户失败"));

        // 重新查询用户以获取完整的角色实体对象
        return crud.findById(userId)
                .map(user -> user.getRoleSet().stream()
                        .map(baseSysRoleMapstruct::entityToVM)
                        .collect(Collectors.toSet()));
    }
}
