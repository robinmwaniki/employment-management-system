package com.ems.security.service;

/** Request attributes captured before trusted forwarded-header processing. */
public final class ClientAddressRequestAttributes {
    public static final String ORIGINAL_REMOTE_ADDRESS =
            ClientAddressRequestAttributes.class.getName() + ".originalRemoteAddress";
    public static final String ORIGINAL_X_FORWARDED_FOR =
            ClientAddressRequestAttributes.class.getName() + ".originalXForwardedFor";
    private ClientAddressRequestAttributes() {}
}
