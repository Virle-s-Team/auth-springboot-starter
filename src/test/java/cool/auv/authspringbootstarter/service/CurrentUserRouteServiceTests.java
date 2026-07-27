package cool.auv.authspringbootstarter.service;

import cool.auv.authspringbootstarter.entity.SysPermission;
import cool.auv.authspringbootstarter.vm.RouteListVM;
import cool.auv.authspringbootstarter.vm.RouteVM;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserRouteServiceTests {

    private final CurrentUserRouteService routeService =
            new CurrentUserRouteService(null, "管理系统", "i-uim:box");

    @Test
    void buildsRoutesFromViewPermissionAndCompletesParentDirectories() {
        SysPermission directory = permission(1L, "领用库管理", "DIRECTORY")
                .setPath("/allocation")
                .setName("allocation")
                .setRenderMenu(true)
                .setSortNo(10);
        SysPermission page = permission(2L, "领用库管理", "MENU")
                .setParent(directory)
                .setPath("/allocation")
                .setName("allocation-page")
                .setComponent("management/allocation/index.vue")
                .setPermission("allocation:view")
                .setRenderMenu(false)
                .setSortNo(1);
        SysPermission button = permission(3L, "新增领用", "BUTTON")
                .setParent(page)
                .setPermission("allocation:add");

        RouteListVM result = routeService.buildRoutes(new HashSet<>(Set.of(page, button)));

        assertThat(result.getData()).hasSize(1);
        RouteVM group = result.getData().getFirst();
        assertThat(group.getMeta().getTitle()).isEqualTo("管理系统");
        assertThat(group.getChildren()).hasSize(1);

        RouteVM directoryRoute = group.getChildren().getFirst();
        assertThat(directoryRoute.getComponent()).isEqualTo("Layout");
        assertThat(directoryRoute.getMeta().getAuth()).isNull();
        assertThat(directoryRoute.getChildren()).hasSize(1);

        RouteVM pageRoute = directoryRoute.getChildren().getFirst();
        assertThat(pageRoute.getComponent()).isEqualTo("management/allocation/index.vue");
        assertThat(pageRoute.getMeta().getAuth()).isEqualTo("allocation:view");
        assertThat(pageRoute.getMeta().getMenu()).isFalse();
        assertThat(pageRoute.getChildren()).isEmpty();
    }

    @Test
    void excludesDisabledRoutesAndButtonPermissions() {
        SysPermission disabledPage = permission(1L, "禁用页面", "MENU")
                .setPath("/disabled")
                .setPermission("disabled:view")
                .setStatus(false);
        SysPermission button = permission(2L, "删除", "BUTTON")
                .setPermission("allocation:delete");

        RouteListVM result = routeService.buildRoutes(Set.of(disabledPage, button));

        assertThat(result.getData().getFirst().getChildren()).isEmpty();
    }

    @Test
    void buildsRootPageFromGrantedViewButton() {
        SysPermission page = permission(1L, "领用库管理", "MENU")
                .setPath("/allocation")
                .setName("allocation")
                .setComponent("management/allocation/index.vue")
                .setRenderMenu(true);
        SysPermission viewPermission = permission(2L, "查看领用库", "BUTTON")
                .setParent(page)
                .setPermission("allocation:view")
                .setRenderMenu(false);

        RouteVM layoutRoute = routeService
                .buildRoutes(Set.of(page, viewPermission))
                .getData()
                .getFirst()
                .getChildren()
                .getFirst();

        assertThat(layoutRoute.getPath()).isEqualTo("/allocation");
        assertThat(layoutRoute.getComponent()).isEqualTo("Layout");
        assertThat(layoutRoute.getMeta().getAuth()).isEqualTo("allocation:view");
        assertThat(layoutRoute.getChildren()).hasSize(1);

        RouteVM pageRoute = layoutRoute.getChildren().getFirst();
        assertThat(pageRoute.getPath()).isEmpty();
        assertThat(pageRoute.getName()).isEqualTo("allocationPage");
        assertThat(pageRoute.getComponent()).isEqualTo("management/allocation/index.vue");
        assertThat(pageRoute.getMeta().getAuth()).isEqualTo("allocation:view");
        assertThat(pageRoute.getMeta().getMenu()).isFalse();
    }

    @Test
    void rejectsAuthorizedMenuWithoutComponent() {
        SysPermission page = permission(1L, "领用库管理", "MENU")
                .setPath("/allocation")
                .setName("allocation");
        SysPermission viewPermission = permission(2L, "查看领用库", "BUTTON")
                .setParent(page)
                .setPermission("allocation:view");

        assertThatThrownBy(() -> routeService.buildRoutes(Set.of(page, viewPermission)))
                .hasMessage("路由组件未配置: allocation");
    }

    @Test
    void sortsRoutesBySortNumberThenId() {
        SysPermission later = permission(2L, "后显示", "MENU")
                .setPath("/later")
                .setComponent("later/index.vue")
                .setPermission("later:view")
                .setSortNo(20);
        SysPermission earlier = permission(3L, "先显示", "MENU")
                .setPath("/earlier")
                .setComponent("earlier/index.vue")
                .setPermission("earlier:view")
                .setSortNo(10);
        SysPermission sameSortLowerId = permission(1L, "同序号较小ID", "MENU")
                .setPath("/same-sort")
                .setComponent("sameSort/index.vue")
                .setPermission("same-sort:view")
                .setSortNo(20);

        List<RouteVM> routes = routeService
                .buildRoutes(Set.of(later, earlier, sameSortLowerId))
                .getData()
                .getFirst()
                .getChildren();

        assertThat(routes)
                .extracting(RouteVM::getPath)
                .containsExactly("/earlier", "/same-sort", "/later");
    }

    private SysPermission permission(Long id, String title, String menuType) {
        return new SysPermission()
                .setId(id)
                .setTitle(title)
                .setMenuType(menuType)
                .setStatus(true);
    }
}
