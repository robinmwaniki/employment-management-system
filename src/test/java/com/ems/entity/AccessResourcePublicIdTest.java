package com.ems.entity;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AccessResourcePublicIdTest {

    @Test
    void accessBundleGeneratesAnImmutablePublicId() throws Exception {
        AccessBundle bundle = new AccessBundle();
        Method callback = AccessBundle.class.getDeclaredMethod("assignPublicId");
        callback.setAccessible(true);
        callback.invoke(bundle);

        UUID generated = bundle.getPublicId();
        assertNotNull(generated);
        callback.invoke(bundle);
        assertEquals(generated, bundle.getPublicId());
    }

    @Test
    void accessRoleGeneratesAnImmutablePublicId() throws Exception {
        AccessRole role = new AccessRole();
        Method callback = AccessRole.class.getDeclaredMethod("assignPublicId");
        callback.setAccessible(true);
        callback.invoke(role);

        UUID generated = role.getPublicId();
        assertNotNull(generated);
        callback.invoke(role);
        assertEquals(generated, role.getPublicId());
    }
}
