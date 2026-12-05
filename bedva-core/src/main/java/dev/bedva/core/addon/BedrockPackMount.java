package dev.bedva.core.addon;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * Read-only access to an unpacked Bedrock pack, a .mcpack, or a .mcpack
 * embedded inside a .mcaddon. Embedded packs are read in place and never
 * extracted or rewritten.
 */
public final class BedrockPackMount implements AutoCloseable {
    private static final int MAX_NESTED_ENTRIES = 20000;
    private static final long MAX_NESTED_INDEX_BYTES = 512L * 1024L * 1024L;
    private static final int MAX_SINGLE_FILE_BYTES = 64 * 1024 * 1024;

    private final Path source;
    private final ZipFile archive;
    private final String embeddedEntry;
    private boolean closed;

    private BedrockPackMount(Path source, ZipFile archive, String embeddedEntry) {
        this.source = source;
        this.archive = archive;
        this.embeddedEntry = embeddedEntry;
    }

    public static BedrockPackMount open(Path source) throws IOException {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        Path normalized = source.toAbsolutePath().normalize();
        if (Files.isDirectory(normalized)) {
            if (!Files.isRegularFile(normalized.resolve("manifest.json"))) {
                throw new IOException("pack directory has no root manifest.json");
            }
            return new BedrockPackMount(normalized, null, null);
        }
        if (!Files.isRegularFile(normalized)
                || !normalized.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                        .endsWith(".mcpack")) {
            throw new IOException("expected an unpacked pack directory or .mcpack archive");
        }
        ZipFile zip = new ZipFile(normalized.toFile());
        boolean valid = false;
        try {
            ZipEntry manifest = zip.getEntry("manifest.json");
            if (manifest == null || manifest.isDirectory()) {
                throw new IOException("archive has no root manifest.json");
            }
            valid = true;
            return new BedrockPackMount(normalized, zip, null);
        } finally {
            if (!valid) zip.close();
        }
    }

    /**
     * Opens a .mcpack entry inside an outer .mcaddon ZIP without extracting it.
     * The entry path must be the exact safe path returned by the archive index.
     */
    public static BedrockPackMount openEmbedded(Path addonArchive, String packEntry)
            throws IOException {
        if (addonArchive == null || packEntry == null) {
            throw new IllegalArgumentException("archive and embedded pack path are required");
        }
        Path normalized = addonArchive.toAbsolutePath().normalize();
        String safe = normalizePath(packEntry);
        if (safe == null || !safe.toLowerCase(java.util.Locale.ROOT).endsWith(".mcpack")) {
            throw new IOException("expected a safe embedded .mcpack path");
        }
        ZipFile outer = new ZipFile(normalized.toFile());
        boolean valid = false;
        try {
            ZipEntry nested = outer.getEntry(safe);
            if (nested == null || nested.isDirectory()) {
                throw new IOException("embedded .mcpack was not found: " + safe);
            }
            try (InputStream raw = outer.getInputStream(nested);
                 ZipInputStream inner = new ZipInputStream(raw)) {
                boolean manifestFound = false;
                int count = 0;
                long scanned = 0;
                ZipEntry entry;
                while ((entry = inner.getNextEntry()) != null) {
                    if (++count > MAX_NESTED_ENTRIES) {
                        throw new IOException("embedded pack has too many entries");
                    }
                    String name = normalizePath(entry.getName());
                    if (name == null) throw new IOException("embedded pack contains an unsafe path");
                    if (!entry.isDirectory() && "manifest.json".equals(name)) {
                        readLimited(inner, 1024 * 1024);
                        manifestFound = true;
                        break;
                    }
                    scanned += drain(inner, MAX_NESTED_INDEX_BYTES - scanned);
                    inner.closeEntry();
                }
                if (!manifestFound) throw new IOException("embedded pack has no root manifest.json");
            }
            valid = true;
            return new BedrockPackMount(normalized, outer, safe);
        } finally {
            if (!valid) outer.close();
        }
    }

    public Path getSource() { return source; }

    /** Returns the entry path for an embedded pack, or null for a direct pack. */
    public String getEmbeddedEntry() { return embeddedEntry; }

    public InputStream openFile(String packPath) throws IOException {
        ensureOpen();
        String safe = normalizePath(packPath);
        if (safe == null) throw new IOException("unsafe or empty pack path");
        if (archive == null) {
            Path file = source.resolve(safe).normalize();
            if (!file.startsWith(source) || !Files.isRegularFile(file)) return null;
            return Files.newInputStream(file);
        }
        if (embeddedEntry == null) {
            ZipEntry entry = archive.getEntry(safe);
            return entry == null || entry.isDirectory() ? null : archive.getInputStream(entry);
        }
        ZipEntry nested = archive.getEntry(embeddedEntry);
        if (nested == null) throw new IOException("embedded pack disappeared from archive");
        try (InputStream raw = archive.getInputStream(nested);
             ZipInputStream inner = new ZipInputStream(raw)) {
            ZipEntry entry;
            int count = 0;
            while ((entry = inner.getNextEntry()) != null) {
                if (++count > MAX_NESTED_ENTRIES) throw new IOException("embedded pack has too many entries");
                String name = normalizePath(entry.getName());
                if (name == null) throw new IOException("embedded pack contains an unsafe path");
                if (!entry.isDirectory() && name.equals(safe)) {
                    return new ByteArrayInputStream(readLimited(inner, MAX_SINGLE_FILE_BYTES));
                }
                inner.closeEntry();
            }
        }
        return null;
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
                        if (normalizePath(relative) != null) files.add(relative);
                    }
                }
            }
        } else if (embeddedEntry == null) {
            Enumeration<? extends ZipEntry> entries = archive.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String safe = normalizePath(entry.getName());
                if (!entry.isDirectory() && safe != null) files.add(safe);
            }
        } else {
            ZipEntry nested = archive.getEntry(embeddedEntry);
            if (nested == null) throw new IOException("embedded pack disappeared from archive");
            try (InputStream raw = archive.getInputStream(nested);
                 ZipInputStream inner = new ZipInputStream(raw)) {
                ZipEntry entry;
                int count = 0;
                long scanned = 0;
                while ((entry = inner.getNextEntry()) != null) {
                    if (++count > MAX_NESTED_ENTRIES) throw new IOException("embedded pack has too many entries");
                    String safe = normalizePath(entry.getName());
                    if (safe == null) throw new IOException("embedded pack contains an unsafe path");
                    if (!entry.isDirectory()) files.add(safe);
                    scanned += drain(inner, MAX_NESTED_INDEX_BYTES - scanned);
                    inner.closeEntry();
                }
            }
        }
        Collections.sort(files);
        return Collections.unmodifiableList(files);
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) throw new IOException("archive entry exceeds its read limit");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static long drain(InputStream input, long remaining) throws IOException {
        if (remaining < 0) throw new IOException("embedded pack scan exceeds its size limit");
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > remaining) throw new IOException("embedded pack scan exceeds its size limit");
        }
        return total;
    }

    private static String normalizePath(String path) {
        if (path == null || path.trim().isEmpty() || path.indexOf('\0') >= 0) return null;
        String value = path.replace('\\', '/');
        while (value.startsWith("./")) value = value.substring(2);
        if (value.startsWith("/") || value.equals("..") || value.contains("../")
                || value.contains("//")) return null;
        return value;
    }

    private void ensureOpen() throws IOException {
        if (closed) throw new IOException("pack mount is closed");
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            if (archive != null) archive.close();
        }
    }
}
