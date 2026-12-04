package dev.bedva.core.addon;

import java.nio.file.Path;
import java.util.List;

/**
 * Coordinates the platform-neutral main-menu add-on import action with a
 * Minecraft-version-specific native file picker.
 *
 * <p>The client adapter supplies a {@link FilePicker} that opens the
 * operating-system or platform-native picker, and a {@link ResultListener}
 * that presents the outcome in the Minecraft UI.</p>
 */
public final class MainMenuAddonImportController {
    private final MainMenuAddonImportButton button;
    private final FilePicker filePicker;
    private final ResultListener resultListener;

    public MainMenuAddonImportController(
            MainMenuAddonImportButton button,
            FilePicker filePicker,
            ResultListener resultListener) {
        if (button == null) {
            throw new IllegalArgumentException("button must not be null");
        }
        if (filePicker == null) {
            throw new IllegalArgumentException("filePicker must not be null");
        }
        if (resultListener == null) {
            throw new IllegalArgumentException("resultListener must not be null");
        }
        this.button = button;
        this.filePicker = filePicker;
        this.resultListener = resultListener;
    }

    /**
     * Called by the Minecraft main-menu adapter when the user presses
     * "Add Add-ons". The picker must restrict visible/selectable files to
     * the supplied extensions.
     */
    public void onButtonPressed() {
        filePicker.open(button.getAcceptedExtensions(), new FileSelectionCallback() {
            @Override
            public void onFileSelected(Path selectedFile) {
                resultListener.onResult(button.selectFile(selectedFile));
            }

            @Override
            public void onCancelled() {
                resultListener.onResult(button.selectFile(null));
            }
        });
    }

    /** Native file-picker boundary implemented by each client adapter. */
    public interface FilePicker {
        void open(List<String> acceptedExtensions, FileSelectionCallback callback);
    }

    /** Result callback supplied by the Minecraft UI adapter. */
    public interface FileSelectionCallback {
        void onFileSelected(Path selectedFile);
        void onCancelled();
    }

    /** Receives the final import, cancellation, or failure result. */
    public interface ResultListener {
        void onResult(MainMenuAddonImportButton.ImportResult result);
    }
}
