package dev.bedva.core.addon;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Platform-neutral definition and action behind BEDVA's main-menu
 * "Add Add-ons" button.
 *
 * <p>A Minecraft client adapter should render this action as a main-menu
 * button, open its native file picker using {@link #getAcceptedExtensions()},
 * and pass the selected path to {@link #selectFile(Path)}.</p>
 */
public final class MainMenuAddonImportButton {
    public static final String BUTTON_ID = "bedva:add_addons";
    public static final String BUTTON_LABEL = "Add Add-ons";

    private final AddonImportService importService;

    public MainMenuAddonImportButton(AddonImportService importService) {
        if (importService == null) {
            throw new IllegalArgumentException("importService must not be null");
        }
        this.importService = importService;
    }

    /** Stable identifier for client adapters registering the menu button. */
    public String getButtonId() {
        return BUTTON_ID;
    }

    /** Text that should be displayed on the Minecraft main-menu button. */
    public String getButtonLabel() {
        return BUTTON_LABEL;
    }

    /**
     * Extensions the native file picker must allow. All other file types
     * should be hidden or rejected by the picker.
     */
    public List<String> getAcceptedExtensions() {
        return AddonImportService.getSupportedExtensions();
    }

    /**
     * Completes the button action after the user selects a file.
     *
     * @param selectedFile selected package path, or null if the picker was
     *                     cancelled
     * @return result describing the import outcome
     */
    public ImportResult selectFile(Path selectedFile) {
        if (selectedFile == null) {
            return ImportResult.cancelled();
        }
        try {
            return ImportResult.imported(importService.importFile(selectedFile));
        } catch (IOException exception) {
            return ImportResult.failed(exception.getMessage());
        }
    }

    /** Immutable outcome of one main-menu import attempt. */
    public static final class ImportResult {
        public enum Status {
            IMPORTED,
            CANCELLED,
            FAILED
        }

        private final Status status;
        private final Path importedFile;
        private final String message;

        private ImportResult(Status status, Path importedFile, String message) {
            this.status = status;
            this.importedFile = importedFile;
            this.message = message;
        }

        private static ImportResult imported(Path file) {
            return new ImportResult(Status.IMPORTED, file, "Add-on added successfully.");
        }

        private static ImportResult cancelled() {
            return new ImportResult(Status.CANCELLED, null, "Add-on selection cancelled.");
        }

        private static ImportResult failed(String message) {
            return new ImportResult(Status.FAILED, null,
                    message == null ? "The add-on could not be imported." : message);
        }

        public Status getStatus() {
            return status;
        }

        /** Returns the copied file path, or null when not imported. */
        public Path getImportedFile() {
            return importedFile;
        }

        /** Human-readable status suitable for a client adapter's UI. */
        public String getMessage() {
            return message;
        }

        public boolean isSuccessful() {
            return status == Status.IMPORTED;
        }
    }
}
