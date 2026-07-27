package cool.auv.authspringbootstarter.config;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class CustomTenantIdentifierResolver implements CurrentTenantIdentifierResolver<String>, HibernatePropertiesCustomizer {
    @Value("${app.default-tenantId:default-tenant}")
    private String defaultTenantId;
    @Override
    public String resolveCurrentTenantIdentifier() {
        if (TenantContext.getTenantId() == null) {
            return defaultTenantId;
        }
        return TenantContext.getTenantId();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }


    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(
                "hibernate.tenant_identifier_resolver",
                this
        );
    }
}
