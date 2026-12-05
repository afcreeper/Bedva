package dev.bedva.core.install;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Minimal relative-path storage contract for a Minecraft game directory.
 *
 * <p>Android front ends can implement this interface with the Storage Access
 * Framework without pretending a {@code content://} URI is a Java NIO Path.
 * Paths are always relative to the selected game-directory root and use '/'
 * separators. Implementations must reject traversal and absolute paths.</p>
 */
public interface GameDirectoryStorage {
    boolean exists(String relativePath) throws IOException;

    boolean isDirectory(String relativePath) throws IOException;

    void createDirectories(String relativePath) throws IOException;

    InputStream openInput(String relativePath) throws IOException;

    /**
     * Opens an output stream. When overwrite is false, an existing file must
     * cause an IOException rather than being truncated.
     */
    OutputStream openOutput(String relativePath, boolean overwrite) throws IOException;

    /**
     * Moves a file without replacing an existing destination. Implementations
     * should use a provider-native rename where available.
     */
    void move(String sourceRelativePath, String targetRelativePath) throws IOException;

    /** Deletes a file or empty directory; returns false when it did not exist. */
    boolean delete(String relativePath) throws IOException;
}
