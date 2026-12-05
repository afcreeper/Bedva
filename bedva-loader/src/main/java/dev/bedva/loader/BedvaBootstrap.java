package dev.bedva.loader;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;

/**
 * Minimal Java 8-compatible BEDVA bootstrap for the Minecraft 1.16.5 test profile.
 * It prepares BEDVA's game-directory folders, records a startup marker, and then
 * delegates to the vanilla Minecraft client main class.
 *
 * This is an installer/launch smoke-test bootstrap, not yet the Bedrock add-on runtime.
 */
public final class BedvaBootstrap {
    private static final String DEFAULT_VANILLA_MAIN = "net.minecraft.client.main.Main";

    private BedvaBootstrap() { }

    public static void main(String[] args) throws Exception {
        Path gameDirectory = resolveGameDirectory();
        prepareBedvaDirectories(gameDirectory);
        writeStartupMarker(gameDirectory);

        String vanillaMainClass = System.getProperty(
                "bedva.vanillaMainClass", DEFAULT_VANILLA_MAIN);
        if (vanillaMainClass.trim().isEmpty()) {
            throw new IllegalStateException("The vanilla Minecraft main class is empty.");
        }

        System.out.println("[BEDVA] Bootstrap started.");
        System.out.println("[BEDVA] Game directory: " + gameDirectory);
        System.out.println("[BEDVA] Add-ons directory: " + gameDirectory.resolve("addons"));
        System.out.println("[BEDVA] Starting vanilla client: " + vanillaMainClass);

        try {
            Class<?> vanillaMain = Class.forName(vanillaMainClass);
            Method main = vanillaMain.getMethod("main", String[].class);
            main.invoke(null, (Object) args);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw exception;
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "Could not find the vanilla client entry point '" + vanillaMainClass
                            + "'. This bootstrap currently targets Minecraft 1.16.5; "
                            + "older versions may require a version-specific launch adapter.",
                    exception);
        }
    }

    private static Path resolveGameDirectory() {
        String configured = System.getProperty("bedva.gameDir");
        Path path = configured == null || configured.trim().isEmpty()
                ? Paths.get(System.getProperty("user.dir", "."))
                : Paths.get(configured);
        return path.toAbsolutePath().normalize();
    }

    private static void prepareBedvaDirectories(Path gameDirectory) throws IOException {
        Files.createDirectories(gameDirectory.resolve("addons"));
        Files.createDirectories(gameDirectory.resolve("bedva").resolve("logs"));
    }

    private static void writeStartupMarker(Path gameDirectory) throws IOException {
        Path marker = gameDirectory.resolve("bedva").resolve("logs").resolve("bootstrap.log");
        String message = "BEDVA bootstrap started at " + Instant.now()
                + System.lineSeparator()
                + "Java: " + System.getProperty("java.version") + System.lineSeparator()
                + "Game directory: " + gameDirectory + System.lineSeparator();
        Files.write(marker, message.getBytes(StandardCharsets.UTF_8));
    }
}
