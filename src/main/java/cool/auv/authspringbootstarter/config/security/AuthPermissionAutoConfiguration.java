package cool.auv.authspringbootstarter.config.security;

import cool.auv.authspringbootstarter.service.AuthPermissionInitializer;
import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 初始化认证授权模块自身使用的菜单和接口权限。
 */
@AutoConfiguration
@ConditionalOnClass(EntityManager.class)
public class AuthPermissionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuthPermissionInitializer authPermissionInitializer(EntityManager entityManager) {
        return new AuthPermissionInitializer(entityManager);
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "app.security.permission-initialization",
            name = "enabled",
            havingValue = "true",
            matchIfMissing = true
    )
    public ApplicationRunner authPermissionApplicationRunner(
            AuthPermissionInitializer initializer) {
        return args -> initializer.initialize();
    }
}
