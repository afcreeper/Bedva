package dev.bedva.api;

/**
 * Event distribution service exposed by the BEDVA runtime.
 */
public interface EventBus {

    /**
     * Registers a listener for the given event type.
     *
     * @param eventType event class to receive
     * @param listener listener callback
     * @param <E> event type
     * @return a handle that can unregister the listener
     */
    <E extends BedvaEvent> EventSubscription register(
            Class<E> eventType, EventListener<? super E> listener);

    /**
     * Publishes an event to listeners registered for its type.
     *
     * @param event event instance
     */
    void post(BedvaEvent event);
}
