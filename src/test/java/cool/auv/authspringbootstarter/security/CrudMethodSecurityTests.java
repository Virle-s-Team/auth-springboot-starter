package cool.auv.authspringbootstarter.security;

import cool.auv.authspringbootstarter.aspect.SecurityGlobalExceptionHandler;
import cool.auv.codegeneratorjpa.core.base.AbstractAuthorizedCrudController;
import cool.auv.codegeneratorjpa.core.base.BaseAutoService;
import cool.auv.codegeneratorjpa.core.service.RequestInterface;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CrudMethodSecurityTests {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deniesCrudCallWithoutRequiredCode() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestConfiguration.class)) {
            SecurityContextHolder.getContext().setAuthentication(
                    new TestingAuthenticationToken("user", "password", "allocation:add"));

            SecuredCrudController controller = context.getBean(SecuredCrudController.class);

            assertThatThrownBy(() -> controller.findById(1L))
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Test
    void allowsCrudCallWithRequiredCode() {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(TestConfiguration.class)) {
            SecurityContextHolder.getContext().setAuthentication(
                    new TestingAuthenticationToken("user", "password", "allocation:view"));

            SecuredCrudController controller = context.getBean(SecuredCrudController.class);

            assertThat(controller.findById(1L).getBody()).isEqualTo("allocation");
        }
    }

    @Test
    void mapsMethodAccessDeniedExceptionToForbiddenHandler() throws Exception {
        ExceptionHandler annotation = SecurityGlobalExceptionHandler.class
                .getMethod(
                        "handle",
                        jakarta.servlet.http.HttpServletRequest.class,
                        jakarta.servlet.http.HttpServletResponse.class,
                        AccessDeniedException.class)
                .getAnnotation(ExceptionHandler.class);

        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).containsExactly(AccessDeniedException.class);
    }

    @Test
    void mapsMethodAuthenticationExceptionToUnauthorized() {
        SecurityGlobalExceptionHandler handler = new SecurityGlobalExceptionHandler();

        assertThat(handler.appExceptionHandler(
                new AuthenticationCredentialsNotFoundException("Authentication required"))
                .getStatusCode()
                .value())
                .isEqualTo(401);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class TestConfiguration {

        @Bean
        SecuredCrudController securedCrudController() {
            return new SecuredCrudController();
        }

        @Bean
        TestService testService() {
            return new TestService();
        }
    }

    static class SecuredCrudController
            extends AbstractAuthorizedCrudController<Object, Long, TestRequest, String> {

        @Override
        public String getPermissionPrefix() {
            return "allocation";
        }
    }

    static class TestRequest implements RequestInterface<Object> {

        @Override
        public Specification<Object> buildSpecification() {
            return (root, query, criteriaBuilder) -> criteriaBuilder.conjunction();
        }
    }

    static class TestService implements BaseAutoService<Object, Long, TestRequest, String> {

        @Override
        public Page<String> findPage(Specification<Object> spec, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public Optional<String> findById(Long id) {
            return Optional.of("allocation");
        }

        @Override
        public String save(String vm) {
            return vm;
        }

        @Override
        public String update(Long id, String vm) {
            return vm;
        }

        @Override
        public void deleteById(Long id) {
        }
    }
}
