package ma.emsi.smartfleet.tracking.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Inscriptions explicites des filtres (ordre garanti) : jeton interne →
 * authentification Gateway (X-User-Id/X-User-Role) → header X-Company-Id.
 * Tous les filtres ne s'appliquent qu'aux requêtes /api/v1/*.
 */
@Configuration
public class TrackingSecurityConfig {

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

    @Bean
    public FilterRegistrationBean<GatewayUserFilter> gatewayUserFilter() {
        FilterRegistrationBean<GatewayUserFilter> reg = new FilterRegistrationBean<>(new GatewayUserFilter());
        reg.addUrlPatterns("/api/v1/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return reg;
    }

    @Bean
    public FilterRegistrationBean<CompanyHeaderFilter> companyHeaderFilter() {
        FilterRegistrationBean<CompanyHeaderFilter> reg = new FilterRegistrationBean<>(new CompanyHeaderFilter());
        reg.addUrlPatterns("/api/v1/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        return reg;
    }
}