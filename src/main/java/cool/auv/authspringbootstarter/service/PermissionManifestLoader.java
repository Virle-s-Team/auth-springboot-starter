package cool.auv.authspringbootstarter.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从当前应用及所有依赖中加载管理资源权限清单。
 */
public class PermissionManifestLoader {

    static final String MANIFEST_PATTERN =
            "classpath*:META-INF/auth-permissions/*.json";

    private final ObjectMapper objectMapper;
    private final PathMatchingResourcePatternResolver resourceResolver;

    public PermissionManifestLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.resourceResolver = new PathMatchingResourcePatternResolver();
    }

    public List<ManagedResourceManifest> load() {
        Map<String, ManagedResourceManifest> manifestsByKey = new LinkedHashMap<>();
        Map<String, String> keysByPermissionPrefix = new LinkedHashMap<>();
        Map<String, ParentDefinition> parentsByKey = new LinkedHashMap<>();
        for (Resource resource : resources()) {
            ManagedResourceManifest manifest = read(resource);
            validate(manifest, resource);

            ManagedResourceManifest existing = manifestsByKey.putIfAbsent(
                    manifest.key(),
                    manifest);
            if (existing != null && !existing.equals(manifest)) {
                throw new IllegalStateException(
                        "管理资源 key 冲突: " + manifest.key()
                                + "，来源: " + existing.source()
                                + " / " + manifest.source());
            }

            String existingKey = keysByPermissionPrefix.putIfAbsent(
                    manifest.permissionPrefix(),
                    manifest.key());
            if (existingKey != null && !existingKey.equals(manifest.key())) {
                throw new IllegalStateException(
                        "权限前缀被多个管理资源使用: "
                                + manifest.permissionPrefix());
            }

            if (StringUtils.hasText(manifest.parentKey())) {
                ParentDefinition parent = ParentDefinition.from(manifest);
                ParentDefinition existingParent = parentsByKey.putIfAbsent(
                        manifest.parentKey(),
                        parent);
                if (existingParent != null && !existingParent.equals(parent)) {
                    throw new IllegalStateException(
                            "父菜单定义冲突: " + manifest.parentKey());
                }
            }
        }
        return manifestsByKey.values().stream()
                .sorted(Comparator
                        .comparing(ManagedResourceManifest::parentKey)
                        .thenComparingInt(ManagedResourceManifest::sortNo)
                        .thenComparing(ManagedResourceManifest::key))
                .toList();
    }

    private List<Resource> resources() {
        try {
            return List.of(resourceResolver.getResources(MANIFEST_PATTERN));
        } catch (IOException e) {
            throw new IllegalStateException("无法扫描管理资源权限清单", e);
        }
    }

    private ManagedResourceManifest read(Resource resource) {
        try (var inputStream = resource.getInputStream()) {
            return objectMapper.readValue(inputStream, ManagedResourceManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "无法读取管理资源权限清单: " + resource.getDescription(),
                    e);
        }
    }

    private void validate(ManagedResourceManifest manifest, Resource resource) {
        List<String> missingFields = new ArrayList<>();
        if (manifest.schemaVersion() != 1) {
            throw new IllegalStateException(
                    "不支持的权限清单版本 " + manifest.schemaVersion()
                            + ": " + resource.getDescription());
        }
        requireText(manifest.source(), "source", missingFields);
        requireText(manifest.key(), "key", missingFields);
        requireText(manifest.title(), "title", missingFields);
        requireText(manifest.path(), "path", missingFields);
        requireText(manifest.name(), "name", missingFields);
        requireText(manifest.component(), "component", missingFields);
        if (StringUtils.hasText(manifest.parentKey())) {
            requireText(manifest.parentTitle(), "parentTitle", missingFields);
            requireText(manifest.parentPath(), "parentPath", missingFields);
        }
        requireText(manifest.permissionPrefix(), "permissionPrefix", missingFields);
        if (!missingFields.isEmpty()) {
            throw new IllegalStateException(
                    "权限清单缺少必要字段 " + missingFields
                            + ": " + resource.getDescription());
        }
    }

    private void requireText(String value, String field, List<String> missingFields) {
        if (!StringUtils.hasText(value)) {
            missingFields.add(field);
        }
    }

    private record ParentDefinition(
            String title,
            String path,
            String icon) {

        private static ParentDefinition from(ManagedResourceManifest manifest) {
            return new ParentDefinition(
                    manifest.parentTitle(),
                    manifest.parentPath(),
                    manifest.parentIcon());
        }
    }
}
