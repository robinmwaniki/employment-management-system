package com.ems.security.service;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TrustedForwardedHeadersFilterTest {

    @Test
    void untrustedPeerCannotRewriteRequestAddressOrScheme() throws Exception {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        TrustedForwardedHeadersFilter filter = new TrustedForwardedHeadersFilter(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.20");
        request.addHeader("X-Forwarded-For", "203.0.113.10");
        request.addHeader("X-Forwarded-Proto", "https");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> {
            HttpServletRequest httpRequest = (HttpServletRequest) wrappedRequest;
            assertThat(httpRequest.getRemoteAddr()).isEqualTo("198.51.100.20");
            assertThat(httpRequest.getScheme()).isEqualTo("http");
            assertThat(resolver.resolve(httpRequest)).isEqualTo("198.51.100.20");
        });
    }

    @Test
    void trustedPeerCanSupplyForwardedSchemeAndClientChain() throws Exception {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver(
                "10.0.0.0/8,192.0.2.0/24");
        TrustedForwardedHeadersFilter filter = new TrustedForwardedHeadersFilter(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.17, 192.0.2.10");
        request.addHeader("X-Forwarded-Proto", "https");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> {
            HttpServletRequest httpRequest = (HttpServletRequest) wrappedRequest;
            assertThat(httpRequest.getScheme()).isEqualTo("https");
            assertThat(resolver.resolve(httpRequest)).isEqualTo("203.0.113.17");
        });
    }
}
