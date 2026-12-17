package com.ems.entity;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies lifecycle generation and immutability of public resource identifiers. */
class BaseEntityPublicIdTests {

    @Test
    void assignsUniquePublicIdsBeforePersistence() {
        TestEntity first = new TestEntity();
        TestEntity second = new TestEntity();

        first.assignPublicId();
        second.assignPublicId();

        assertThat(first.getPublicId()).isNotNull();
        assertThat(second.getPublicId()).isNotNull();
        assertThat(first.getPublicId()).isNotEqualTo(second.getPublicId());
    }

    @Test
    void doesNotReplaceAnExistingPublicId() {
        TestEntity entity = new TestEntity();
        UUID assigned = UUID.randomUUID();
        entity.assign(assigned);

        entity.assignPublicId();

        assertThat(entity.getPublicId()).isEqualTo(assigned);
    }

    @Test
    void exposesNoPublicIdMutator() {
        assertThat(TestEntity.class.getSuperclass().getDeclaredMethods())
                .noneMatch(method -> method.getName().equals("setPublicId"));
    }

    private static final class TestEntity extends BaseEntity {
        void assign(UUID publicId) {
            // A persisted identifier is populated by JPA, not changed by callers.
            try {
                var field = BaseEntity.class.getDeclaredField("publicId");
                field.setAccessible(true);
                field.set(this, publicId);
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        }
    }
}
