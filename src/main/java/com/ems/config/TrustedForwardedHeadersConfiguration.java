package com.ems.config;

import com.ems.security.service.LoginClientAddressResolver;
import com.ems.security.service.TrustedForwardedHeadersFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Restricts forwarded-header processing to explicitly configured proxy peers. */
@Configuration
public class TrustedForwardedHeadersConfiguration {
    @Bean
    FilterRegistrationBean<TrustedForwardedHeadersFilter> trustedForwardedHeadersFilter(
            LoginClientAddressResolver addressResolver) {
        FilterRegistrationBean<TrustedForwardedHeadersFilter> registration =
                new FilterRegistrationBean<>();
        registration.setFilter(new TrustedForwardedHeadersFilter(addressResolver));
        registration.setName("trustedForwardedHeadersFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
