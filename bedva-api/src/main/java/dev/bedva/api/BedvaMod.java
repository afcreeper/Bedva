package dev.bedva.api;

/**
 * Entry point implemented by a BEDVA extension.
 *
 * <p>BEDVA calls {@link #onInitialize(BedvaContext)} after constructing the
 * extension and making its runtime services available.</p>
 */
public interface BedvaMod {

    /**
     * Initializes this extension.
     *
     * @param context services and environment information provided by BEDVA
     */
    void onInitialize(BedvaContext context);

    /**
     * Called when BEDVA is shutting down normally.
     *
     * <p>Implementations should release resources they own. The default is a
     * no-op so simple extensions do not need to implement it.</p>
     */
    default void onShutdown() {
        // Optional lifecycle callback.
    }
}
