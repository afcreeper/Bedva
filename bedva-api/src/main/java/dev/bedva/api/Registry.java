package dev.bedva.api;

import java.util.Collection;
import java.util.Optional;

/**
 * Registry contract for objects managed by BEDVA.
 *
 * <p>Concrete registry types and the objects they accept are supplied by
 * BEDVA and its game-version adapters. Registration timing and duplicate-id
 * policy are defined by each registry implementation.</p>
 *
 * @param <T> registered object type
 */
public interface Registry<T> {

    Registration<T> register(ResourceId id, T value);

    Optional<T> get(ResourceId id);

    boolean contains(ResourceId id);

    Collection<Registration<T>> getEntries();
}
