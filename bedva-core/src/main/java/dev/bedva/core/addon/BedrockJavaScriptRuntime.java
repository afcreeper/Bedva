package dev.bedva.core.addon;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.PolyglotAccess;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.ResourceLimits;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.EnvironmentAccess;

import java.nio.charset.StandardCharsets;

/**
 * Executes a single JavaScript source file in a fresh, restricted GraalJS
 * context. This is an engine foundation; it does not provide Bedrock modules
 * or connect script calls to Minecraft.
 *
 * <p>Each invocation gets a new context with no Java host access, no host
 * class lookup, no filesystem/network IO, no environment access, and a
 * statement-count limit. A context is always closed after execution.</p>
 */
public final class BedrockJavaScriptRuntime {
    public static final int DEFAULT_MAX_SOURCE_BYTES = 2 * 1024 * 1024;
    public static final long DEFAULT_MAX_STATEMENTS = 100_000L;

    private final int maxSourceBytes;
    private final long maxStatements;

    public BedrockJavaScriptRuntime() {
        this(DEFAULT_MAX_SOURCE_BYTES, DEFAULT_MAX_STATEMENTS);
    }

    public BedrockJavaScriptRuntime(int maxSourceBytes, long maxStatements) {
        if (maxSourceBytes <= 0) {
            throw new IllegalArgumentException("maxSourceBytes must be positive");
        }
        if (maxStatements <= 0) {
            throw new IllegalArgumentException("maxStatements must be positive");
        }
        this.maxSourceBytes = maxSourceBytes;
        this.maxStatements = maxStatements;
    }

    /**
     * Executes JavaScript source and returns its final expression value.
     * Imports such as {@code @minecraft/server} are not resolved yet.
     */
    public ExecutionResult execute(String sourceName, String source) {
        if (sourceName == null || sourceName.trim().isEmpty()) {
            throw new IllegalArgumentException("sourceName is required");
        }
        if (source == null) {
            throw new IllegalArgumentException("source is required");
        }

        int sourceBytes = source.getBytes(StandardCharsets.UTF_8).length;
        if (sourceBytes > maxSourceBytes) {
            return ExecutionResult.failure(
                    Status.SOURCE_TOO_LARGE,
                    "JavaScript source exceeds the configured "
                            + maxSourceBytes + " byte limit.");
        }

        ResourceLimits limits = ResourceLimits.newBuilder()
                .statementLimit(maxStatements, null)
                .build();

        try (Context context = Context.newBuilder("js")
                .allowAllAccess(false)
                .allowHostAccess(HostAccess.NONE)
                .allowHostClassLookup(className -> false)
                .allowIO(false)
                .allowCreateThread(false)
                .allowNativeAccess(false)
                .allowEnvironmentAccess(EnvironmentAccess.NONE)
                .allowPolyglotAccess(PolyglotAccess.NONE)
                .resourceLimits(limits)
                .build()) {
            Value value = context.eval("js", source);
            return ExecutionResult.success(value.toString());
        } catch (PolyglotException exception) {
            if (exception.isResourceExhausted() || exception.isCancelled()) {
                return ExecutionResult.failure(
                        Status.RESOURCE_LIMIT,
                        "JavaScript execution stopped after reaching a runtime resource limit.");
            }
            return ExecutionResult.failure(
                    Status.SCRIPT_ERROR,
                    safeMessage(exception));
        } catch (RuntimeException exception) {
            return ExecutionResult.failure(
                    Status.RUNTIME_ERROR,
                    safeMessage(exception));
        }
    }

    private static String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return throwable.getClass().getSimpleName();
        }
        return message.length() > 1000 ? message.substring(0, 1000) : message;
    }

    public enum Status {
        SUCCESS,
        SOURCE_TOO_LARGE,
        RESOURCE_LIMIT,
        SCRIPT_ERROR,
        RUNTIME_ERROR
    }

    public static final class ExecutionResult {
        private final Status status;
        private final String value;
        private final String message;

        private ExecutionResult(Status status, String value, String message) {
            this.status = status;
            this.value = value;
            this.message = message;
        }

        private static ExecutionResult success(String value) {
            return new ExecutionResult(Status.SUCCESS, value, null);
        }

        private static ExecutionResult failure(Status status, String message) {
            return new ExecutionResult(status, null, message);
        }

        public Status getStatus() {
            return status;
        }

        public boolean isSuccessful() {
            return status == Status.SUCCESS;
        }

        /** String representation of the final JavaScript expression, or null on failure. */
        public String getValue() {
            return value;
        }

        /** Diagnostic message, or null on success. */
        public String getMessage() {
            return message;
        }
    }
}
