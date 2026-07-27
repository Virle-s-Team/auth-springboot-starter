package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.entity.SysUser;
import cool.auv.authspringbootstarter.security.principal.SimpleUser;
import cool.auv.authspringbootstarter.utils.SecurityContextUtil;
import cool.auv.authspringbootstarter.vm.RouteListVM;
import cool.auv.authspringbootstarter.vm.RouteVM;
import cool.auv.codegeneratorjpa.core.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 根据当前用户的角色权限和直接权限生成前端动态路由。
 */
@Service
public class CurrentUserRouteService {

    private static final String BUTTON_MENU_TYPE = "BUTTON";
    private static final String MENU_MENU_TYPE = "MENU";
    private static final String LAYOUT_COMPONENT = "Layout";
    private static final String VIEW_PERMISSION_SUFFIX = ":view";

    private final SysUserService sysUserService;
    private final String routeGroupTitle;
    private final String routeGroupIcon;

    public CurrentUserRouteService(
            SysUserService sysUserService,
            @Value("${app.security.route-group.title:管理系统}") String routeGroupTitle,
            @Value("${app.security.route-group.icon:i-uim:box}") String routeGroupIcon) {
        this.sysUserService = sysUserService;
        this.routeGroupTitle = routeGroupTitle;
        this.routeGroupIcon = routeGroupIcon;
    }

    /**
     * 获取当前用户可访问的路由树。
     *
     * <p>角色只负责聚合权限。路由由非 BUTTON 类型的权限节点生成，并自动补齐
     * 已授权节点的有效祖先目录。</p>
     */
    @Transactional(readOnly = true)
    public RouteListVM getCurrentUserRoutes() {
        SimpleUser principal = SecurityContextUtil.getCurrentUser()
                .orElseThrow(() -> new AppException("用户未登录"));
        SysUser currentUser = sysUserService.loadUserWithAuthorities(principal.getUserId());

        Set<SysPermission> grantedPermissions = currentUser.getAllPermission();
        return buildRoutes(grantedPermissions);
    }

    RouteListVM buildRoutes(Set<SysPermission> grantedPermissions) {
        Map<Long, SysPermission> includedPermissions = new LinkedHashMap<>();
        Map<Long, String> routeAuthCodes = new LinkedHashMap<>();
        grantedPermissions.forEach(permission -> collectAuthorizedRoute(
                permission,
                includedPermissions,
                routeAuthCodes));

        List<RouteVM> rootRoutes = includedPermissions.values().stream()
                .filter(permission -> isRoot(permission, includedPermissions))
                .sorted(permissionComparator())
                .map(permission -> toRootRoute(
                        permission,
                        includedPermissions,
                        routeAuthCodes))
                .toList();

        RouteVM routeGroup = new RouteVM()
                .setMeta(new RouteVM.Meta()
                        .setTitle(routeGroupTitle)
                        .setIcon(routeGroupIcon))
                .setChildren(rootRoutes);

        return new RouteListVM().setData(List.of(routeGroup));
    }

    private boolean isRoutePermission(SysPermission permission) {
        return permission != null
                && permission.getId() != null
                && !Boolean.FALSE.equals(permission.getStatus())
                && !BUTTON_MENU_TYPE.equalsIgnoreCase(permission.getMenuType());
    }

    private void collectAuthorizedRoute(
            SysPermission permission,
            Map<Long, SysPermission> includedPermissions,
            Map<Long, String> routeAuthCodes) {
        if (permission == null || Boolean.FALSE.equals(permission.getStatus())) {
            return;
        }

        if (isRoutePermission(permission) && StringUtils.hasText(permission.getPermission())) {
            includeAuthorizedRoute(
                    permission,
                    permission.getPermission(),
                    includedPermissions,
                    routeAuthCodes);
            return;
        }

        if (isViewPermission(permission) && isRoutePermission(permission.getParent())) {
            includeAuthorizedRoute(
                    permission.getParent(),
                    permission.getPermission(),
                    includedPermissions,
                    routeAuthCodes);
        }
    }

    private void includeAuthorizedRoute(
            SysPermission routePermission,
            String authCode,
            Map<Long, SysPermission> includedPermissions,
            Map<Long, String> routeAuthCodes) {
        if (!hasActiveAncestorChain(routePermission)) {
            return;
        }
        includeWithAncestors(routePermission, includedPermissions);
        routeAuthCodes.putIfAbsent(routePermission.getId(), authCode);
    }

    private boolean isViewPermission(SysPermission permission) {
        return BUTTON_MENU_TYPE.equalsIgnoreCase(permission.getMenuType())
                && StringUtils.hasText(permission.getPermission())
                && permission.getPermission().endsWith(VIEW_PERMISSION_SUFFIX);
    }

    private boolean hasActiveAncestorChain(SysPermission permission) {
        Set<Long> visited = new HashSet<>();
        SysPermission current = permission;
        while (current != null) {
            if (current.getId() == null
                    || !visited.add(current.getId())
                    || Boolean.FALSE.equals(current.getStatus())
                    || BUTTON_MENU_TYPE.equalsIgnoreCase(current.getMenuType())) {
                return false;
            }
            current = current.getParent();
        }
        return true;
    }

    private void includeWithAncestors(
            SysPermission permission,
            Map<Long, SysPermission> includedPermissions) {
        SysPermission current = permission;
        while (current != null && current.getId() != null) {
            includedPermissions.putIfAbsent(current.getId(), current);
            current = current.getParent();
        }
    }

    private boolean isRoot(
            SysPermission permission,
            Map<Long, SysPermission> includedPermissions) {
        return permission.getParent() == null
                || permission.getParent().getId() == null
                || !includedPermissions.containsKey(permission.getParent().getId());
    }

    private RouteVM toRootRoute(
            SysPermission permission,
            Map<Long, SysPermission> includedPermissions,
            Map<Long, String> routeAuthCodes) {
        if (MENU_MENU_TYPE.equalsIgnoreCase(permission.getMenuType())) {
            RouteVM pageRoute = toRoute(
                    permission,
                    includedPermissions,
                    routeAuthCodes);
            pageRoute
                    .setPath("")
                    .setName(StringUtils.hasText(permission.getName())
                            ? permission.getName() + "Page"
                            : null);
            pageRoute.getMeta().setMenu(false);

            return new RouteVM()
                    .setPath(permission.getPath())
                    .setName(permission.getName())
                    .setComponent(LAYOUT_COMPONENT)
                    .setMeta(new RouteVM.Meta()
                            .setTitle(permission.getTitle())
                            .setIcon(permission.getIcon())
                            .setAuth(routeAuthCodes.get(permission.getId()))
                            .setLink(permission.getLink()))
                    .setChildren(List.of(pageRoute));
        }

        RouteVM route = toRoute(
                permission,
                includedPermissions,
                routeAuthCodes);
        if (!StringUtils.hasText(route.getComponent()) && !route.getChildren().isEmpty()) {
            route.setComponent(LAYOUT_COMPONENT);
        }
        return route;
    }

    private RouteVM toRoute(
            SysPermission permission,
            Map<Long, SysPermission> includedPermissions,
            Map<Long, String> routeAuthCodes) {
        List<RouteVM> children = includedPermissions.values().stream()
                .filter(candidate -> candidate.getParent() != null
                        && permission.getId().equals(candidate.getParent().getId()))
                .sorted(permissionComparator())
                .map(child -> toRoute(child, includedPermissions, routeAuthCodes))
                .toList();

        String component = permission.getComponent();
        if (MENU_MENU_TYPE.equalsIgnoreCase(permission.getMenuType())
                && !StringUtils.hasText(component)
                && !StringUtils.hasText(permission.getLink())) {
            throw new AppException("路由组件未配置: " + permission.getName());
        }

        RouteVM.Meta meta = new RouteVM.Meta()
                .setTitle(permission.getTitle())
                .setIcon(permission.getIcon())
                .setAuth(routeAuthCodes.get(permission.getId()))
                .setLink(permission.getLink());
        if (Boolean.FALSE.equals(permission.getRenderMenu())) {
            meta.setMenu(false);
        }

        return new RouteVM()
                .setPath(permission.getPath())
                .setName(permission.getName())
                .setComponent(component)
                .setMeta(meta)
                .setChildren(children);
    }

    private Comparator<SysPermission> permissionComparator() {
        return Comparator
                .comparing(SysPermission::getSortNo, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(SysPermission::getId);
    }
}
