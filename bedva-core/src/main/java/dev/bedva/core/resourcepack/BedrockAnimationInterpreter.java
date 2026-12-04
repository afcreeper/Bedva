package dev.bedva.core.resourcepack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import java.util.Map;

/**
 * Interprets the structural data in Bedrock animation resource definitions.
 *
 * <p>Bone channels and keyframes are preserved as JSON values because their
 * values may contain Molang expressions or time-keyed structures. This class
 * does not sample timelines, evaluate Molang, blend animations, or render.</p>
 */
public final class BedrockAnimationInterpreter {
    private static final int MAX_JSON_BYTES = 4 * 1024 * 1024;
    private static final int MAX_FILES = 2000;
    private static final int MAX_ANIMATIONS = 8192;
    private static final int MAX_BONES_PER_ANIMATION = 4096;

    public Result interpret(BedrockPackMount pack) throws IOException {
        if (pack == null) throw new IllegalArgumentException("pack must not be null");
        List<Animation> animations = new ArrayList<Animation>();
        List<String> diagnostics = new ArrayList<String>();
        int inspected = 0;

        for (String path : pack.listFiles()) {
            if (!path.startsWith("animations/") || !path.toLowerCase().endsWith(".json")) continue;
            if (++inspected > MAX_FILES) {
                diagnostics.add("Animation file limit reached (" + MAX_FILES + ")");
                break;
            }
            try (InputStream input = pack.openFile(path)) {
                if (input == null) {
                    diagnostics.add(path + ": file disappeared while reading");
                    continue;
                }
                JsonElement parsed = JsonParser.parseString(
                        new String(readBounded(input), StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    diagnostics.add(path + ": expected a JSON object at the root");
                    continue;
                }
                JsonElement container = parsed.getAsJsonObject().get("animations");
                if (container == null || !container.isJsonObject()) {
                    diagnostics.add(path + ": missing animations object");
                    continue;
                }
                for (Map.Entry<String, JsonElement> entry : container.getAsJsonObject().entrySet()) {
                    if (animations.size() >= MAX_ANIMATIONS) {
                        diagnostics.add("Animation count limit reached (" + MAX_ANIMATIONS + ")");
                        break;
                    }
                    if (!entry.getValue().isJsonObject()) {
                        diagnostics.add(path + ": animation '" + entry.getKey() + "' must be an object");
                        continue;
                    }
                    Animation animation = parseAnimation(path, entry.getKey(),
                            entry.getValue().getAsJsonObject(), diagnostics);
                    if (animation != null) animations.add(animation);
                }
            } catch (RuntimeException | IOException exception) {
                diagnostics.add(path + ": " + safeMessage(exception));
            }
        }
        return new Result(animations, diagnostics);
    }

    private static Animation parseAnimation(String path, String identifier, JsonObject json,
            List<String> diagnostics) {
        Double length = optionalNumber(json.get("animation_length"), path,
                identifier + ".animation_length", diagnostics);
        Boolean loop = optionalBooleanOrString(json.get("loop"), path,
                identifier + ".loop", diagnostics);
        Boolean override = optionalBoolean(json.get("override_previous_animation"), path,
                identifier + ".override_previous_animation", diagnostics);
        JsonElement blendWeight = copy(json.get("blend_weight"));
        JsonElement startDelay = copy(json.get("start_delay"));
        JsonElement loopDelay = copy(json.get("loop_delay"));

        Map<String, BoneAnimation> bones = new LinkedHashMap<String, BoneAnimation>();
        JsonElement bonesNode = json.get("bones");
        if (bonesNode != null) {
            if (!bonesNode.isJsonObject()) {
                diagnostics.add(path + ": animation '" + identifier + "' bones must be an object");
            } else {
                int count = 0;
                for (Map.Entry<String, JsonElement> entry : bonesNode.getAsJsonObject().entrySet()) {
                    if (++count > MAX_BONES_PER_ANIMATION) {
                        diagnostics.add(path + ": animation '" + identifier + "' bone limit reached");
                        break;
                    }
                    if (!entry.getValue().isJsonObject()) {
                        diagnostics.add(path + ": animation '" + identifier
                                + "' bone '" + entry.getKey() + "' must be an object");
                        continue;
                    }
                    JsonObject channels = entry.getValue().getAsJsonObject();
                    JsonElement position = channel(channels, "position", path, identifier,
                            entry.getKey(), diagnostics);
                    JsonElement rotation = channel(channels, "rotation", path, identifier,
                            entry.getKey(), diagnostics);
                    JsonElement scale = channel(channels, "scale", path, identifier,
                            entry.getKey(), diagnostics);
                    bones.put(entry.getKey(), new BoneAnimation(position, rotation, scale));
                }
            }
        }
        return new Animation(path, identifier, length, loop, override, blendWeight,
                startDelay, loopDelay, bones, json);
    }

    private static JsonElement channel(JsonObject channels, String name, String path,
            String animation, String bone, List<String> diagnostics) {
        JsonElement value = channels.get(name);
        if (value == null) return null;
        if (!(value.isJsonArray() || value.isJsonObject() || value.isJsonPrimitive())) {
            diagnostics.add(path + ": invalid " + name + " channel for " + animation + "/" + bone);
            return null;
        }
        return value.deepCopy();
    }

    private static Double optionalNumber(JsonElement value, String path, String field,
            List<String> diagnostics) {
        if (value == null) return null;
        try {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                double number = value.getAsDouble();
                if (Double.isFinite(number)) return number;
            }
        } catch (RuntimeException ignored) {
            // Report the malformed value below.
        }
        diagnostics.add(path + ": " + field + " must be a finite number");
        return null;
    }

    private static Boolean optionalBooleanOrString(JsonElement value, String path,
            String field, List<String> diagnostics) {
        if (value == null) return null;
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String text = value.getAsString();
            if ("loop".equals(text)) return Boolean.TRUE;
            if ("hold_on_last_frame".equals(text) || "once".equals(text)) return Boolean.FALSE;
        }
        diagnostics.add(path + ": " + field + " has an unsupported value");
        return null;
    }

    private static Boolean optionalBoolean(JsonElement value, String path, String field,
            List<String> diagnostics) {
        if (value == null) return null;
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        diagnostics.add(path + ": " + field + " must be a boolean");
        return null;
    }

    private static JsonElement copy(JsonElement value) {
        return value == null ? null : value.deepCopy();
    }

    private static byte[] readBounded(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_JSON_BYTES) throw new IOException("Animation JSON exceeds the 4 MiB limit");
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty()
                ? exception.getClass().getSimpleName() : message;
    }

    public static final class BoneAnimation {
        private final JsonElement position;
        private final JsonElement rotation;
        private final JsonElement scale;
        private BoneAnimation(JsonElement position, JsonElement rotation, JsonElement scale) {
            this.position = copy(position);
            this.rotation = copy(rotation);
            this.scale = copy(scale);
        }
        public JsonElement getPosition() { return copy(position); }
        public JsonElement getRotation() { return copy(rotation); }
        public JsonElement getScale() { return copy(scale); }
    }

    public static final class Animation {
        private final String sourcePath;
        private final String identifier;
        private final Double animationLength;
        private final Boolean loop;
        private final Boolean overridePreviousAnimation;
        private final JsonElement blendWeight;
        private final JsonElement startDelay;
        private final JsonElement loopDelay;
        private final Map<String, BoneAnimation> bones;
        private final JsonObject rawDefinition;

        private Animation(String sourcePath, String identifier, Double animationLength,
                Boolean loop, Boolean overridePreviousAnimation, JsonElement blendWeight,
                JsonElement startDelay, JsonElement loopDelay, Map<String, BoneAnimation> bones,
                JsonObject rawDefinition) {
            this.sourcePath = sourcePath;
            this.identifier = identifier;
            this.animationLength = animationLength;
            this.loop = loop;
            this.overridePreviousAnimation = overridePreviousAnimation;
            this.blendWeight = copy(blendWeight);
            this.startDelay = copy(startDelay);
            this.loopDelay = copy(loopDelay);
            this.bones = Collections.unmodifiableMap(new LinkedHashMap<String, BoneAnimation>(bones));
            this.rawDefinition = rawDefinition.deepCopy();
        }
        public String getSourcePath() { return sourcePath; }
        public String getIdentifier() { return identifier; }
        public Double getAnimationLength() { return animationLength; }
        public Boolean getLoop() { return loop; }
        public Boolean getOverridePreviousAnimation() { return overridePreviousAnimation; }
        public JsonElement getBlendWeight() { return copy(blendWeight); }
        public JsonElement getStartDelay() { return copy(startDelay); }
        public JsonElement getLoopDelay() { return copy(loopDelay); }
        public Map<String, BoneAnimation> getBones() { return bones; }
        public JsonObject getRawDefinition() { return rawDefinition.deepCopy(); }
    }

    public static final class Result {
        private final List<Animation> animations;
        private final List<String> diagnostics;
        private Result(List<Animation> animations, List<String> diagnostics) {
            this.animations = Collections.unmodifiableList(new ArrayList<Animation>(animations));
            this.diagnostics = Collections.unmodifiableList(new ArrayList<String>(diagnostics));
        }
        public List<Animation> getAnimations() { return animations; }
        public List<String> getDiagnostics() { return diagnostics; }
        public int getAnimationCount() { return animations.size(); }
    }
}
