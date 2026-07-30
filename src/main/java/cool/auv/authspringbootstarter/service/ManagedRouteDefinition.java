package cool.auv.authspringbootstarter.service;

/**
 * 第三方应用声明的自定义页面路由。
 */
public record ManagedRouteDefinition(
        String key,
        String title,
        String path,
        String name,
        String component,
        String permission,
        Boolean renderMenu,
        Integer sortNo,
        String icon,
        String description) {
}
