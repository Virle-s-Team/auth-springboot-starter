package cool.auv.authspringbootstarter.service;

import java.util.List;

/**
 * 编译期生成的管理资源权限清单。
 */
public record ManagedResourceManifest(
        int schemaVersion,
        String source,
        String key,
        String title,
        String path,
        String name,
        String component,
        String icon,
        Boolean renderMenu,
        int sortNo,
        String parentKey,
        String parentTitle,
        String parentPath,
        String parentIcon,
        String permissionPrefix,
        List<String> operations) {
}
