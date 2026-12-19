package com.mornfire.ymondf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServiceRegistryTest {
    interface Greeter {
        String greet();
    }

    @Test
    void resolvesRegisteredService() {
        ServiceRegistry registry = new ServiceRegistry().freeze();
        ServiceRegistry fresh = new ServiceRegistry();
        fresh.register(Greeter.class, () -> "hi").freeze();

        assertEquals("hi", fresh.get(Greeter.class).greet());
        assertTrue(fresh.isFrozen());
        assertEquals(1, fresh.size());
        assertTrue(registry.find(Greeter.class).isEmpty());
    }

    @Test
    void rejectsDuplicateAndLateRegistration() {
        ServiceRegistry registry = new ServiceRegistry();
        registry.register(Greeter.class, () -> "a");

        assertThrows(IllegalStateException.class, () -> registry.register(Greeter.class, () -> "b"));
        registry.freeze();
        assertThrows(IllegalStateException.class, () -> registry.register(Runnable.class, () -> { }));
    }

    @Test
    void missingServiceFailsLoudly() {
        ServiceRegistry registry = new ServiceRegistry().freeze();
        assertThrows(IllegalStateException.class, () -> registry.get(Greeter.class));
    }
}
