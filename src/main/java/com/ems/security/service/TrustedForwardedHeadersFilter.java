package com.ems.security.service;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.ForwardedHeaderFilter;
import org.springframework.web.filter.OncePerRequestFilter;

/** Applies forwarded-header semantics only when the transport peer is trusted. */
public final class TrustedForwardedHeadersFilter extends OncePerRequestFilter {
    private final LoginClientAddressResolver addressResolver;
    private final ForwardedHeaderFilter forwardedHeaderFilter = new ForwardedHeaderFilter();

    public TrustedForwardedHeadersFilter(LoginClientAddressResolver addressResolver) {
        this.addressResolver = addressResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String immediatePeer = request.getRemoteAddr();
        request.setAttribute(ClientAddressRequestAttributes.ORIGINAL_REMOTE_ADDRESS, immediatePeer);
        request.setAttribute(ClientAddressRequestAttributes.ORIGINAL_X_FORWARDED_FOR,
                request.getHeader("X-Forwarded-For"));

        if (addressResolver.isTrustedProxyAddress(immediatePeer)) {
            forwardedHeaderFilter.doFilter(request, response, filterChain);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
