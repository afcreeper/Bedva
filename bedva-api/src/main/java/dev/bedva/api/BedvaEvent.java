package dev.bedva.api;

/**
 * Base type for events published through the BEDVA event bus.
 *
 * <p>Events should generally be immutable. Cancellation semantics, where
 * needed, belong to specific event types rather than this base class.</p>
 */
public interface BedvaEvent {
}
