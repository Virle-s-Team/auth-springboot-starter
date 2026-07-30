package cool.auv.authspringbootstarter.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.util.StringUtils;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 从当前应用及所有依赖中加载自定义页面路由清单。
 */
public class ManagedRouteManifestLoader {

    static final List<String> MANIFEST_PATTERNS = List.of(
            "classpath*:META-INF/auth-routes/*.yml",
            "classpath*:META-INF/auth-routes/*.yaml");

    private final YAMLMapper yamlMapper;
    private final PathMatchingResourcePatternResolver resourceResolver;

    public ManagedRouteManifestLoader(YAMLMapper yamlMapper) {
        this.yamlMapper = yamlMapper;
        this.resourceResolver = new PathMatchingResourcePatternResolver();
    }

    public List<ManagedRouteManifest> load() {
        List<ManagedRouteManifest> manifests = new ArrayList<>();
        Set<String> managedKeys = new HashSet<>();
        Set<String> permissions = new HashSet<>();
        Set<String> routeNames = new HashSet<>();

        for (Resource resource : resources()) {
            ManagedRouteManifest manifest = read(resource);
            validate(manifest, resource, managedKeys, permissions, routeNames);
            manifests.add(manifest);
        }
        return List.copyOf(manifests);
    }

    private List<Resource> resources() {
        List<Resource> resources = new ArrayList<>();
        try {
            for (String pattern : MANIFEST_PATTERNS) {
                resources.addAll(List.of(resourceResolver.getResources(pattern)));
            }
            return resources;
        } catch (IOException e) {
            throw new IllegalStateException("无法扫描自定义路由权限清单", e);
        }
    }

    private ManagedRouteManifest read(Resource resource) {
        try (var inputStream = resource.getInputStream()) {
            return yamlMapper.readValue(inputStream, ManagedRouteManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "无法读取自定义路由权限清单: " + resource.getDescription(),
                    e);
        }
    }

    private void validate(
            ManagedRouteManifest manifest,
            Resource resource,
            Set<String> managedKeys,
            Set<String> permissions,
            Set<String> routeNames) {
        if (manifest.schemaVersion() != 1) {
            throw new IllegalStateException(
                    "不支持的自定义路由清单版本 " + manifest.schemaVersion()
                            + ": " + resource.getDescription());
        }
        requireText(manifest.resourceKey(), "resourceKey", resource);
        if (manifest.routes() == null || manifest.routes().isEmpty()) {
            throw new IllegalStateException(
                    "自定义路由清单 routes 不能为空: " + resource.getDescription());
        }

        for (ManagedRouteDefinition route : manifest.routes()) {
            requireText(route.key(), "routes[].key", resource);
            requireText(route.title(), "routes[].title", resource);
            requireText(route.path(), "routes[].path", resource);
            requireText(route.name(), "routes[].name", resource);
            requireText(route.component(), "routes[].component", resource);
            requireText(route.permission(), "routes[].permission", resource);

            String managedKey = managedKey(manifest.resourceKey(), route.key());
            requireUnique(managedKeys, managedKey, "自定义路由 key", resource);
            requireUnique(
                    permissions,
                    route.permission().trim(),
                    "自定义路由权限编码",
                    resource);
            requireUnique(
                    routeNames,
                    route.name().trim(),
                    "自定义路由名称",
                    resource);
        }
    }

    private void requireText(String value, String field, Resource resource) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(
                    "自定义路由清单字段 " + field + " 不能为空: "
                            + resource.getDescription());
        }
    }

    private void requireUnique(
            Set<String> values,
            String value,
            String description,
            Resource resource) {
        if (!values.add(value)) {
            throw new IllegalStateException(
                    description + " 存在重复声明: " + value
                            + "，来源: " + resource.getDescription());
        }
    }

    static String managedKey(String resourceKey, String routeKey) {
        return "route:" + resourceKey.trim() + ":" + routeKey.trim();
    }
}
