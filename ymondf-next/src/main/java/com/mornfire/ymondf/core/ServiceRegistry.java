package com.mornfire.ymondf.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ServiceRegistry {
    private final Map<Class<?>, Object> services = new HashMap<>();
    private boolean frozen;

    public <T> ServiceRegistry register(Class<T> type, T service) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(service, "service");
        if (frozen) {
            throw new IllegalStateException("service registry is frozen: " + type.getName());
        }
        if (!type.isInstance(service)) {
            throw new IllegalArgumentException(service.getClass().getName() + " is not a " + type.getName());
        }
        if (services.putIfAbsent(type, service) != null) {
            throw new IllegalStateException("service already registered: " + type.getName());
        }
        return this;
    }

    public <T> T get(Class<T> type) {
        T service = type.cast(services.get(type));
        if (service == null) {
            throw new IllegalStateException("service not registered: " + type.getName());
        }
        return service;
    }

    public <T> Optional<T> find(Class<T> type) {
        return Optional.ofNullable(type.cast(services.get(type)));
    }

    public ServiceRegistry freeze() {
        frozen = true;
        return this;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public int size() {
        return services.size();
    }
}
