package dev.bedva.core.resourcepack;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.bedva.core.addon.BedrockPackMount;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reads Bedrock resource-pack localization metadata and .lang translation files.
 *
 * <p>Language files are read from texts/languages.json and texts/*.lang.
 * Translation values are kept as authored text; formatting placeholders are
 * not expanded and no game-specific locale fallback is performed here.</p>
 */
public final class BedrockLanguageInterpreter {
    private static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_FILES = 2000;
    private static final int MAX_ENTRIES_PER_FILE = 50000;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");
        List<String> languages = new ArrayList<String>();
        Map<String, Map<String, String>> translations =
                new LinkedHashMap<String, Map<String, String>>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            String lower = path.toLowerCase(Locale.ROOT);
            if (!lower.equals("texts/languages.json")
                    && !(lower.startsWith("texts/") && lower.endsWith(".lang"))) continue;
            if (++inspected > MAX_FILES) {
                diagnostics.add("Localization file limit reached (" + MAX_FILES + ")");
                break;
            }
            try (InputStream input = pack.openFile(path)) {
                if (input == null) {
                    diagnostics.add(path + ": file disappeared while reading");
                    continue;
                }
                String content = new String(readBounded(input), StandardCharsets.UTF_8);
                if (content.startsWith("\uFEFF")) content = content.substring(1);
                if (lower.equals("texts/languages.json")) {
                    readLanguageList(path, content, languages, diagnostics);
                } else {
                    String locale = path.substring("texts/".length(), path.length() - ".lang".length())
                            .replace('\\', '/');
                    if (locale.isEmpty() || locale.contains("/") || locale.equals(".") || locale.equals("..")) {
                        diagnostics.add(path + ": invalid locale filename");
                        continue;
                    }
                    Map<String, String> entries = parseLang(path, content, diagnostics);
                    Map<String, String> previous = translations.put(locale,
                            Collections.unmodifiableMap(entries));
                    if (previous != null) diagnostics.add(path + ": duplicate locale overrides an earlier file");
                    if (!languages.contains(locale)) languages.add(locale);
                }
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }
        return new Result(languages, translations, diagnostics);
    }

    private static void readLanguageList(String path, String content, List<String> languages,
            List<String> diagnostics) {
        JsonElement parsed = JsonParser.parseString(content);
        if (!parsed.isJsonArray()) {
            diagnostics.add(path + ": expected a JSON array of locale identifiers");
            return;
        }
        for (JsonElement element : parsed.getAsJsonArray()) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                diagnostics.add(path + ": ignored non-string language entry");
                continue;
            }
            String locale = element.getAsString().trim();
            if (!locale.isEmpty() && !languages.contains(locale)) languages.add(locale);
        }
    }

    private static Map<String, String> parseLang(String path, String content,
            List<String> diagnostics) {
        Map<String, String> entries = new LinkedHashMap<String, String>();
        String[] lines = content.split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (i == 0 && line.startsWith("\uFEFF")) line = line.substring(1);
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int separator = line.indexOf('=');
            if (separator < 0) {
                diagnostics.add(path + ":" + (i + 1) + ": ignored line without '='");
                continue;
            }
            String key = line.substring(0, separator).trim();
            if (key.isEmpty()) {
                diagnostics.add(path + ":" + (i + 1) + ": ignored empty translation key");
                continue;
            }
            String value = line.substring(separator + 1);
            String previous = entries.put(key, value);
            if (previous != null) {
                diagnostics.add(path + ":" + (i + 1) + ": duplicate key '" + key + "' overrides earlier value");
            }
            if (entries.size() >= MAX_ENTRIES_PER_FILE) {
                diagnostics.add(path + ": translation entry limit reached");
                break;
            }
        }
        return entries;
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_FILE_BYTES) throw new IOException("Localization file exceeds the 2 MiB limit");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }

    public static final class Result {
        private final List<String> languages;
        private final Map<String, Map<String, String>> translations;
        private final List<String> diagnostics;

        private Result(List<String> languages, Map<String, Map<String, String>> translations,
                List<String> diagnostics) {
            this.languages = Collections.unmodifiableList(new ArrayList<String>(languages));
            Map<String, Map<String, String>> copy = new LinkedHashMap<String, Map<String, String>>();
            for (Map.Entry<String, Map<String, String>> entry : translations.entrySet()) {
                copy.put(entry.getKey(), Collections.unmodifiableMap(
                        new LinkedHashMap<String, String>(entry.getValue())));
            }
            this.translations = Collections.unmodifiableMap(copy);
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<String> getLanguages() { return languages; }
        public Map<String, Map<String, String>> getTranslations() { return translations; }
        public Map<String, String> getTranslations(String locale) {
            Map<String, String> values = translations.get(locale);
            return values == null ? Collections.<String, String>emptyMap() : values;
        }
        public String getTranslation(String locale, String key) {
            Map<String, String> values = translations.get(locale);
            return values == null ? null : values.get(key);
        }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getLanguageCount() { return languages.size(); }
        public int getTranslationCount(String locale) {
            Map<String, String> values = translations.get(locale);
            return values == null ? 0 : values.size();
        }
    }
}
