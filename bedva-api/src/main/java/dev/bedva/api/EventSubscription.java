package dev.bedva.api;

/**
 * Handle for a listener registration.
 *
 * <p>Calling {@link #unregister()} more than once must be safe.</p>
 */
public interface EventSubscription {
    void unregister();
    boolean isRegistered();
}
