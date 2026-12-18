package com.ems.security.service;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class LoginClientAddressResolver {
    private final List<String> trustedProxyCidrs;

    public LoginClientAddressResolver(
            @Value("${EMS_TRUSTED_PROXY_CIDRS:}") String trustedProxyCidrs) {
        this.trustedProxyCidrs = Arrays.stream(trustedProxyCidrs.split(","))
                .map(String::trim).filter(value -> !value.isEmpty()).toList();
    }

    public String resolveCurrentClientAddress() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) return "unknown";
        return resolve(servletAttributes.getRequest());
    }

    public String resolve(HttpServletRequest request) {
        String immediatePeer = originalRemoteAddress(request);
        InetAddress peer = parseAddress(immediatePeer);
        if (peer == null) return "unknown";
        if (!isTrustedProxy(peer)) return peer.getHostAddress();

        String forwardedFor = originalForwardedFor(request);
        if (forwardedFor == null || forwardedFor.isBlank()) return peer.getHostAddress();
        String[] chain = forwardedFor.split(",");
        for (int index = chain.length - 1; index >= 0 && isTrustedProxy(peer); index--) {
            InetAddress candidate = parseAddress(chain[index]);
            if (candidate == null) return peer.getHostAddress();
            peer = candidate;
        }
        return peer.getHostAddress();
    }

    public boolean isTrustedProxyAddress(String address) {
        InetAddress parsed = parseAddress(address);
        return parsed != null && isTrustedProxy(parsed);
    }

    private String originalRemoteAddress(HttpServletRequest request) {
        Object captured = request.getAttribute(ClientAddressRequestAttributes.ORIGINAL_REMOTE_ADDRESS);
        return captured instanceof String value ? value : request.getRemoteAddr();
    }

    private String originalForwardedFor(HttpServletRequest request) {
        Object captured = request.getAttribute(ClientAddressRequestAttributes.ORIGINAL_X_FORWARDED_FOR);
        return captured instanceof String value ? value : request.getHeader("X-Forwarded-For");
    }

    private boolean isStrictIpv4(String value) {
        if (!value.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        for (String octet : value.split("\\.")) {
            if (octet.length() > 1 && octet.startsWith("0")) return false;
            try {
                if (Integer.parseInt(octet) > 255) return false;
            } catch (NumberFormatException exception) {
                return false;
            }
        }
        return true;
    }

    private boolean isTrustedProxy(InetAddress address) {
        return trustedProxyCidrs.stream().anyMatch(cidr -> contains(cidr, address));
    }

    private boolean contains(String cidr, InetAddress address) {
        String[] parts = cidr.split("/", -1);
        if (parts.length > 2) return false;
        InetAddress network = parseAddress(parts[0]);
        if (network == null || network.getAddress().length != address.getAddress().length) return false;
        int prefixLength;
        try {
            prefixLength = parts.length == 1 ? network.getAddress().length * 8 : Integer.parseInt(parts[1]);
        } catch (NumberFormatException exception) {
            return false;
        }
        byte[] networkBytes = network.getAddress();
        byte[] addressBytes = address.getAddress();
        // A /0 trust rule would make every remote peer trusted and defeat the boundary.
        if (prefixLength < 1 || prefixLength > networkBytes.length * 8) return false;
        int wholeBytes = prefixLength / 8;
        int remainingBits = prefixLength % 8;
        for (int index = 0; index < wholeBytes; index++) {
            if (networkBytes[index] != addressBytes[index]) return false;
        }
        if (remainingBits == 0) return true;
        int mask = 0xff << (8 - remainingBits);
        return (networkBytes[wholeBytes] & mask) == (addressBytes[wholeBytes] & mask);
    }

    private InetAddress parseAddress(String rawAddress) {
        if (rawAddress == null) return null;
        String value = rawAddress.trim();
        if (value.startsWith("[") && value.endsWith("]")) value = value.substring(1, value.length() - 1);
        int zone = value.indexOf('%');
        if (zone >= 0) value = value.substring(0, zone);
        if (!(isStrictIpv4(value) || (value.contains(":") && value.matches("(?i)[0-9a-f:]+")))) {
            return null;
        }
        try {
            return InetAddress.getByName(value);
        } catch (UnknownHostException exception) {
            return null;
        }
    }
}
