package cool.auv.authspringbootstarter.service;

import java.util.List;

/**
 * 第三方应用随包提供的自定义页面路由清单。
 */
public record ManagedRouteManifest(
        int schemaVersion,
        String resourceKey,
        List<ManagedRouteDefinition> routes) {
}
