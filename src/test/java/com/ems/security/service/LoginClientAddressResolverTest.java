package com.ems.security.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LoginClientAddressResolverTest {

    @Test
    void wildcardTrustedProxyCidrDoesNotTrustEveryPeer() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("0.0.0.0/0");
        assertThat(resolver.isTrustedProxyAddress("198.51.100.20")).isFalse();
    }

    @Test
    void ignoresForwardedHeadersFromUntrustedPeers() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.20");
        request.addHeader("X-Forwarded-For", "203.0.113.10");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.20");
    }

    @Test
    void selectsFirstUntrustedAddressFromTrustedProxyChain() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver(
                "10.0.0.0/8,192.0.2.0/24");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "203.0.113.17, 192.0.2.10");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.17");
    }

    @Test
    void malformedForwardedAddressFallsBackToImmediatePeer() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "not-an-ip");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.8");
    }

    @Test
    void abbreviatedIpv4ForwardedAddressIsRejected() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "127.1");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.8");
    }

    @Test
    void nonCanonicalIpv4ForwardedAddressIsRejected() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");
        request.addHeader("X-Forwarded-For", "010.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.8");
    }

    @Test
    void trustedProxyWithoutForwardedHeaderUsesPeerAddress() {
        LoginClientAddressResolver resolver = new LoginClientAddressResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.8");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.8");
    }
}
