package dev.bedva.api;

/**
 * Immutable result describing a registered object.
 *
 * @param <T> registered object type
 */
public final class Registration<T> {
    private final ResourceId id;
    private final T value;

    public Registration(ResourceId id, T value) {
        if (id == null) throw new IllegalArgumentException("id must not be null");
        if (value == null) throw new IllegalArgumentException("value must not be null");
        this.id = id;
        this.value = value;
    }

    public ResourceId getId() { return id; }
    public T getValue() { return value; }
}
