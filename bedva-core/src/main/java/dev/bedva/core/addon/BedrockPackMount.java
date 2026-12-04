package dev.bedva.core.addon;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Read-only access to original files in an unpacked Bedrock pack or .mcpack.
 * No Java resource pack is generated and source files are never rewritten.
 */
public final class BedrockPackMount implements AutoCloseable {
    private final Path source;
    private final ZipFile archive;
    private boolean closed;

    private BedrockPackMount(Path source, ZipFile archive) {
        this.source = source;
        this.archive = archive;
    }

    public static BedrockPackMount open(Path source) throws IOException {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        Path normalized = source.toAbsolutePath().normalize();
        if (Files.isDirectory(normalized)) {
            if (!Files.isRegularFile(normalized.resolve("manifest.json"))) {
                throw new IOException("pack directory has no root manifest.json");
            }
            return new BedrockPackMount(normalized, null);
        }
        if (!Files.isRegularFile(normalized)
                || !normalized.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                        .endsWith(".mcpack")) {
            throw new IOException("expected an unpacked pack directory or .mcpack archive");
        }
        ZipFile zip = new ZipFile(normalized.toFile());
        ZipEntry manifest = zip.getEntry("manifest.json");
        if (manifest == null || manifest.isDirectory()) {
            zip.close();
            throw new IOException("archive has no root manifest.json");
        }
        return new BedrockPackMount(normalized, zip);
    }

    public Path getSource() {
        return source;
    }

    public InputStream openFile(String packPath) throws IOException {
        ensureOpen();
        String safe = normalizePath(packPath);
        if (safe == null) {
            throw new IOException("unsafe or empty pack path");
        }
        if (archive == null) {
            Path file = source.resolve(safe).normalize();
            if (!file.startsWith(source) || !Files.isRegularFile(file)) {
                return null;
            }
            return Files.newInputStream(file);
        }
        ZipEntry entry = archive.getEntry(safe);
        return entry == null || entry.isDirectory() ? null : archive.getInputStream(entry);
    }

    public List<String> listFiles() throws IOException {
        ensureOpen();
        List<String> files = new ArrayList<String>();
        if (archive == null) {
            try (java.util.stream.Stream<Path> paths = Files.walk(source)) {
                java.util.Iterator<Path> iterator = paths.iterator();
                while (iterator.hasNext()) {
                    Path path = iterator.next();
                    if (Files.isRegularFile(path)) {
                        String relative = source.relativize(path).toString().replace('\\', '/');
                        if (normalizePath(relative) != null) {
                            files.add(relative);
                        }
                    }
                }
            }
        } else {
            Enumeration<? extends ZipEntry> entries = archive.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String safe = normalizePath(entry.getName());
                if (!entry.isDirectory() && safe != null) {
                    files.add(safe);
                }
            }
        }
        Collections.sort(files);
        return Collections.unmodifiableList(files);
    }

    private static String normalizePath(String path) {
        if (path == null || path.trim().isEmpty() || path.indexOf('\0') >= 0) {
            return null;
        }
        String value = path.replace('\\', '/');
        while (value.startsWith("./")) {
            value = value.substring(2);
        }
        if (value.startsWith("/") || value.equals("..") || value.contains("../")
                || value.contains("//")) {
            return null;
        }
        return value;
    }

    private void ensureOpen() throws IOException {
        if (closed) {
            throw new IOException("pack mount is closed");
        }
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            if (archive != null) {
                archive.close();
            }
        }
    }
}
