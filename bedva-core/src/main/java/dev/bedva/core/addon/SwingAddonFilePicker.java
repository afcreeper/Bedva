package dev.bedva.core.addon;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Desktop file-picker implementation for BEDVA's add-on import controller.
 *
 * <p>This provides a Swing-based desktop picker with an extension filter.
 * A Minecraft-version adapter can supply it to
 * {@link MainMenuAddonImportController}. It does not itself add a button to
 * Minecraft's menu.</p>
 */
public final class SwingAddonFilePicker implements MainMenuAddonImportController.FilePicker {
    @Override
    public void open(List<String> acceptedExtensions,
                     MainMenuAddonImportController.FileSelectionCallback callback) {
        if (acceptedExtensions == null || acceptedExtensions.isEmpty()) {
            throw new IllegalArgumentException("acceptedExtensions must not be empty");
        }
        if (callback == null) {
            throw new IllegalArgumentException("callback must not be null");
        }

        final List<String> normalizedExtensions = normalizeExtensions(acceptedExtensions);
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                JFileChooser chooser = new JFileChooser();
                chooser.setDialogTitle("Add Minecraft Bedrock Add-on");
                chooser.setDialogType(JFileChooser.OPEN_DIALOG);
                chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
                chooser.setMultiSelectionEnabled(false);
                chooser.setAcceptAllFileFilterUsed(false);

                String[] suffixes = new String[normalizedExtensions.size()];
                for (int i = 0; i < normalizedExtensions.size(); i++) {
                    String extension = normalizedExtensions.get(i);
                    suffixes[i] = extension.substring(1);
                }
                chooser.setFileFilter(new FileNameExtensionFilter(
                        "Bedrock add-ons (" + String.join(", ", normalizedExtensions) + ")",
                        suffixes));

                int result = chooser.showOpenDialog(null);
                if (result != JFileChooser.APPROVE_OPTION) {
                    callback.onCancelled();
                    return;
                }

                File selected = chooser.getSelectedFile();
                if (selected == null || !selected.isFile()
                        || !hasSupportedExtension(selected.getName(), normalizedExtensions)) {
                    callback.onCancelled();
                    return;
                }
                Path selectedPath = selected.toPath();
                callback.onFileSelected(selectedPath);
            }
        });
    }

    private static List<String> normalizeExtensions(List<String> extensions) {
        List<String> normalized = new ArrayList<String>();
        for (String extension : extensions) {
            if (extension == null) {
                continue;
            }
            String value = extension.trim().toLowerCase(Locale.ROOT);
            if (!value.startsWith(".")) {
                value = "." + value;
            }
            if ((".mcpack".equals(value) || ".mcaddon".equals(value))
                    && !normalized.contains(value)) {
                normalized.add(value);
            }
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "Only .mcpack and .mcaddon extensions are supported");
        }
        return normalized;
    }

    private static boolean hasSupportedExtension(String fileName, List<String> extensions) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        for (String extension : extensions) {
            if (lowerName.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }
}
