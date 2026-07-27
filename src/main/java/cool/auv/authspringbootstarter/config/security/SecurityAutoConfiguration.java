package cool.auv.authspringbootstarter.config.security;

import cool.auv.authspringbootstarter.config.TenantIdFilter;
import cool.auv.authspringbootstarter.config.security.jwt.JWTFilter;
import cool.auv.authspringbootstarter.config.security.jwt.TokenProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

@Configuration
@EnableMethodSecurity
@ConditionalOnClass(SecurityFilterChain.class)
@ComponentScan(basePackages = "cool.auv.authspringbootstarter")
@EntityScan(basePackages = "cool.auv.authspringbootstarter.entity")
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityAutoConfiguration {

    private HttpSecurity configureCommon(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .logout(LogoutConfigurer::permitAll);
    }

    @Bean
    @Order(1)
    public SecurityFilterChain authFilterChain(HttpSecurity http, SecurityProperties properties) throws Exception {
        http = configureCommon(http);

        // 合并默认公开路径和配置的公开路径
        List<String> defaultPaths = Arrays.asList("/api/v1/auth/**", "/swagger-ui/**", "/v3/api-docs/**");
        List<String> configuredPaths = properties.getPublicPaths();

        String[] allPaths = Stream.concat(defaultPaths.stream(),
                configuredPaths != null ? configuredPaths.stream() : Stream.empty())
                .distinct()
                .toArray(String[]::new);

        http
                .addFilterAfter(new TenantIdFilter(), SecurityContextHolderFilter.class)
                .securityMatcher(allPaths)
                .authorizeHttpRequests(authorize -> authorize
                        .anyRequest().permitAll()
                );
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain defaultFilterChain(HttpSecurity http, TokenProvider tokenProvider) throws Exception {
        http = configureCommon(http);
        http
                .addFilterBefore(new JWTFilter(tokenProvider), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(authorize -> authorize
                        .anyRequest().authenticated()
                );
        return http.build();
    }
}
