package cool.auv.authspringbootstarter.config.security;

import cool.auv.authspringbootstarter.service.AdminAccountInitializer;
import cool.auv.authspringbootstarter.service.AuthManagedRouteInitializer;
import cool.auv.authspringbootstarter.service.AuthPermissionInitializer;
import cool.auv.authspringbootstarter.service.ManagedRouteManifestLoader;
import cool.auv.authspringbootstarter.service.PermissionManifestLoader;
import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * 初始化认证授权模块自身使用的菜单和接口权限。
 */
@AutoConfiguration
@ConditionalOnClass(EntityManager.class)
@EnableConfigurationProperties({
        PermissionInitializationProperties.class,
        AdminBootstrapProperties.class
})
public class AuthPermissionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public PermissionManifestLoader permissionManifestLoader(ObjectMapper objectMapper) {
        return new PermissionManifestLoader(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthPermissionInitializer authPermissionInitializer(
            EntityManager entityManager,
            PermissionManifestLoader manifestLoader) {
        return new AuthPermissionInitializer(entityManager, manifestLoader);
    }

    @Bean
    @ConditionalOnMissingBean
    public ManagedRouteManifestLoader managedRouteManifestLoader() {
        return new ManagedRouteManifestLoader(new YAMLMapper());
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthManagedRouteInitializer authManagedRouteInitializer(
            EntityManager entityManager,
            ManagedRouteManifestLoader manifestLoader) {
        return new AuthManagedRouteInitializer(entityManager, manifestLoader);
    }

    @Bean
    @ConditionalOnMissingBean
    public AdminAccountInitializer adminAccountInitializer(
            EntityManager entityManager,
            AdminBootstrapProperties properties,
            @Value("${app.default-tenantId:default-tenant}") String tenantId) {
        return new AdminAccountInitializer(entityManager, properties, tenantId);
    }

    @Bean
    public ApplicationRunner authPermissionApplicationRunner(
            AuthPermissionInitializer initializer,
            AuthManagedRouteInitializer managedRouteInitializer,
            PermissionInitializationProperties properties,
            AdminAccountInitializer adminAccountInitializer) {
        return args -> {
            initializer.initialize(properties.effectiveMode());
            managedRouteInitializer.initialize(properties.effectiveMode());
            adminAccountInitializer.initialize();
        };
    }
}
