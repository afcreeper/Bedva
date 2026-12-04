package dev.bedva.api;

/** Receives events of a registered type. */
public interface EventListener<E extends BedvaEvent> {
    void onEvent(E event);
}
