package dev.bedva.forge;

import dev.bedva.core.addon.BedrockAddonProcessor;
import dev.bedva.core.addon.BedrockScriptModuleInterpreter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.EnvironmentAccess;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.PolyglotAccess;
import org.graalvm.polyglot.ResourceLimits;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * First, deliberately small Bedrock Script API bridge.
 * Supported: named @minecraft/server imports, world.sendMessage,
 * playerSpawn subscriptions, player name/id/sendMessage, and system.run.
 */
public final class BedvaScriptRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("bedva/scripts");
    private static final int MAX_SOURCE_BYTES = 2 * 1024 * 1024;
    private static final Pattern SERVER_IMPORT = Pattern.compile(
            "(?m)^\\s*import\\s*\\{([^}]+)}\\s*from\\s*['\"]@minecraft/server['\"]\\s*;?\\s*$");

    private final MinecraftServer server;
    private final List<ScriptSession> sessions = new ArrayList<>();

    public BedvaScriptRuntime(MinecraftServer server) {
        this.server = server;
    }

    public void load(BedrockAddonProcessor.DirectoryResult result) {
        close();
        for (BedrockAddonProcessor.ImportedAddon addon : result.getAddons()) {
            for (BedrockAddonProcessor.PackResult pack : addon.getResult().getPacks()) {
                BedrockScriptModuleInterpreter.Result scripts = pack.getScripts();
                if (scripts == null) continue;
                for (BedrockScriptModuleInterpreter.ScriptModule module : scripts.getModules()) {
                    if (!module.isEntryPointValid() || module.getSource() == null) continue;
                    if (!"javascript".equalsIgnoreCase(module.getLanguage())) continue;
                    ScriptSession session = new ScriptSession(pack.getName(), module.getEntryPoint());
                    if (session.start(module.getSource())) sessions.add(session);
                }
            }
        }
        LOGGER.info("Started {} Bedrock script entry point(s).", sessions.size());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (ScriptSession session : sessions) session.firePlayerSpawn(player);
    }

    public void close() {
        for (ScriptSession session : sessions) session.close();
        sessions.clear();
    }

    private final class ScriptSession {
        private final String packName;
        private final String entryPoint;
        private final List<Value> playerSpawnCallbacks = new ArrayList<>();
        private Context context;

        private ScriptSession(String packName, String entryPoint) {
            this.packName = packName;
            this.entryPoint = entryPoint;
        }

        private boolean start(String source) {
            if (source.getBytes(StandardCharsets.UTF_8).length > MAX_SOURCE_BYTES) {
                LOGGER.warn("Skipped oversized script {} ({})", packName, entryPoint);
                return false;
            }
            try {
                context = Context.newBuilder("js")
                        .allowAllAccess(false)
                        .allowHostAccess(HostAccess.NONE)
                        .allowHostClassLookup(name -> false)
                        .allowIO(false)
                        .allowCreateThread(false)
                        .allowNativeAccess(false)
                        .allowEnvironmentAccess(EnvironmentAccess.NONE)
                        .allowPolyglotAccess(PolyglotAccess.NONE)
                        .resourceLimits(ResourceLimits.newBuilder()
                                .statementLimit(100_000, null).build())
                        .build();

                Map<String, Object> playerSpawn = new LinkedHashMap<>();
                playerSpawn.put("subscribe", (ProxyExecutable) args -> {
                    if (args.length != 1 || !args[0].canExecute()) {
                        throw new IllegalArgumentException("playerSpawn.subscribe expects a callback");
                    }
                    playerSpawnCallbacks.add(args[0]);
                    return null;
                });

                Map<String, Object> afterEvents = new LinkedHashMap<>();
                afterEvents.put("playerSpawn", ProxyObject.fromMap(playerSpawn));

                Map<String, Object> world = new LinkedHashMap<>();
                world.put("afterEvents", ProxyObject.fromMap(afterEvents));
                world.put("sendMessage", (ProxyExecutable) args -> {
                    if (args.length > 0) {
                        server.getPlayerList().broadcastSystemMessage(
                                Component.literal(safeText(args[0].toString())), false);
                    }
                    return null;
                });

                Map<String, Object> system = new LinkedHashMap<>();
                system.put("run", (ProxyExecutable) args -> {
                    if (args.length != 1 || !args[0].canExecute()) {
                        throw new IllegalArgumentException("system.run expects a callback");
                    }
                    Value callback = args[0];
                    server.execute(() -> invoke(callback));
                    return 0;
                });

                Map<String, Object> api = new LinkedHashMap<>();
                api.put("world", ProxyObject.fromMap(world));
                api.put("system", ProxyObject.fromMap(system));
                context.getBindings("js").putMember("__bedva", ProxyObject.fromMap(api));
                context.eval("js", rewriteServerImports(source));
                LOGGER.info("Started script {}:{}", packName, entryPoint);
                return true;
            } catch (Exception exception) {
                LOGGER.warn("Could not start script {}:{}: {}",
                        packName, entryPoint, safeMessage(exception));
                close();
                return false;
            }
        }

        private void firePlayerSpawn(ServerPlayer player) {
            if (context == null || playerSpawnCallbacks.isEmpty()) return;
            Map<String, Object> playerApi = new LinkedHashMap<>();
            playerApi.put("name", player.getGameProfile().getName());
            playerApi.put("id", player.getUUID().toString());
            playerApi.put("sendMessage", (ProxyExecutable) args -> {
                if (args.length > 0) {
                    player.sendSystemMessage(Component.literal(safeText(args[0].toString())));
                }
                return null;
            });

            Map<String, Object> event = new LinkedHashMap<>();
            event.put("player", ProxyObject.fromMap(playerApi));
            event.put("initialSpawn", true);
            Value eventValue = ProxyObject.fromMap(event);
            for (Value callback : new ArrayList<>(playerSpawnCallbacks)) {
                invoke(callback, eventValue);
            }
        }

        private void invoke(Value callback, Value... args) {
            if (context == null) return;
            boolean entered = false;
            try {
                context.enter();
                entered = true;
                callback.execute(args);
            } catch (Exception exception) {
                LOGGER.warn("Script callback failed in {}:{}: {}",
                        packName, entryPoint, safeMessage(exception));
            } finally {
                if (entered && context != null) context.leave();
            }
        }

        private void close() {
            if (context != null) {
                try {
                    context.close(true);
                } catch (Exception ignored) {
                    // A failed guest context must not prevent server shutdown.
                }
                context = null;
                playerSpawnCallbacks.clear();
            }
        }
    }

    private static String rewriteServerImports(String source) {
        Matcher matcher = SERVER_IMPORT.matcher(source);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String[] names = matcher.group(1).trim().split(",");
            List<String> normalized = new ArrayList<>();
            for (String name : names) {
                String item = name.trim();
                if (item.isEmpty()) continue;
                String[] alias = item.split("\\s+as\\s+");
                normalized.add(alias.length == 2 ? alias[0] + ": " + alias[1] : item);
            }
            matcher.appendReplacement(output, Matcher.quoteReplacement(
                    "const { " + String.join(", ", normalized) + " } = globalThis.__bedva;"));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private static String safeText(String value) {
        return value.length() > 2048 ? value.substring(0, 2048) : value;
    }

    private static String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank()
                ? throwable.getClass().getSimpleName()
                : (message.length() > 500 ? message.substring(0, 500) : message);
    }
}
