package ma.emsi.smartfleet.auth.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Enregistre le filtre de jeton interne (ordre 0, /api/v1/*). */
@Configuration
public class AuthSecurityConfig {

    @Bean
    public FilterRegistrationBean<InternalTokenFilter> internalTokenFilter(
            @Value("${smartfleet.security.internal-token}") String internalToken,
            @Value("${smartfleet.security.bypass-internal-token:false}") boolean bypass) {
        FilterRegistrationBean<InternalTokenFilter> reg =
                new FilterRegistrationBean<>(new InternalTokenFilter(internalToken, bypass));
        reg.addUrlPatterns("/api/v1/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return reg;
    }
}