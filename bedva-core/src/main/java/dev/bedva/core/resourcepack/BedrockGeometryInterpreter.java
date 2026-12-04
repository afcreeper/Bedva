package dev.bedva.core.resourcepack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts Bedrock minecraft:geometry JSON into immutable, typed model data.
 *
 * <p>This class interprets geometry structure only. It does not render models
 * or apply Minecraft-version-specific coordinate and UV conventions.</p>
 */
public final class BedrockGeometryInterpreter {
    private static final int MAX_GEOMETRIES = 256;
    private static final int MAX_BONES = 4096;
    private static final int MAX_CUBES_PER_GEOMETRY = 16384;

    public Result interpret(JsonObject root) {
        if (root == null) {
            throw new IllegalArgumentException("root must not be null");
        }

        List<Geometry> geometries = new ArrayList<Geometry>();
        List<String> diagnostics = new ArrayList<String>();
        JsonElement definitions = root.get("minecraft:geometry");
        if (definitions == null) {
            definitions = root.get("geometry");
        }
        if (definitions == null || !definitions.isJsonArray()) {
            diagnostics.add("missing minecraft:geometry array");
            return new Result(geometries, diagnostics);
        }

        JsonArray array = definitions.getAsJsonArray();
        if (array.size() > MAX_GEOMETRIES) {
            diagnostics.add("geometry count exceeds limit of " + MAX_GEOMETRIES);
        }
        int count = Math.min(array.size(), MAX_GEOMETRIES);
        for (int i = 0; i < count; i++) {
            JsonElement element = array.get(i);
            if (!element.isJsonObject()) {
                diagnostics.add("geometry[" + i + "]: expected an object");
                continue;
            }
            try {
                Geometry geometry = parseGeometry(element.getAsJsonObject(), i, diagnostics);
                if (geometry != null) {
                    geometries.add(geometry);
                }
            } catch (IllegalArgumentException exception) {
                diagnostics.add("geometry[" + i + "]: " + exception.getMessage());
            }
        }
        return new Result(geometries, diagnostics);
    }

    private Geometry parseGeometry(JsonObject object, int index, List<String> diagnostics) {
        JsonObject description = object.has("description")
                && object.get("description").isJsonObject()
                ? object.getAsJsonObject("description") : new JsonObject();
        String identifier = string(description, "identifier");
        if (identifier == null || identifier.trim().isEmpty()) {
            diagnostics.add("geometry[" + index + "]: missing description.identifier");
            return null;
        }

        int textureWidth = positiveInt(description, "texture_width", 64, diagnostics, identifier);
        int textureHeight = positiveInt(description, "texture_height", 64, diagnostics, identifier);
        double visibleBoundsWidth = number(description, "visible_bounds_width", 0.0,
                diagnostics, identifier);
        double visibleBoundsHeight = number(description, "visible_bounds_height", 0.0,
                diagnostics, identifier);
        double[] visibleBoundsOffset = vector(description.get("visible_bounds_offset"), 3,
                new double[] {0.0, 0.0, 0.0}, diagnostics, identifier + " visible_bounds_offset");

        JsonElement bonesElement = object.get("bones");
        if (bonesElement == null || !bonesElement.isJsonArray()) {
            diagnostics.add(identifier + ": missing bones array");
            return new Geometry(identifier, textureWidth, textureHeight,
                    visibleBoundsWidth, visibleBoundsHeight, visibleBoundsOffset,
                    Collections.<Bone>emptyList());
        }

        JsonArray bonesArray = bonesElement.getAsJsonArray();
        if (bonesArray.size() > MAX_BONES) {
            diagnostics.add(identifier + ": bone count exceeds limit of " + MAX_BONES);
        }
        List<Bone> bones = new ArrayList<Bone>();
        int cubeCount = 0;
        int boneLimit = Math.min(bonesArray.size(), MAX_BONES);
        for (int i = 0; i < boneLimit; i++) {
            JsonElement boneElement = bonesArray.get(i);
            if (!boneElement.isJsonObject()) {
                diagnostics.add(identifier + ": bones[" + i + "] is not an object");
                continue;
            }
            Bone bone = parseBone(boneElement.getAsJsonObject(), identifier, i, diagnostics);
            if (bone != null) {
                cubeCount += bone.getCubes().size();
                bones.add(bone);
            }
        }
        if (cubeCount > MAX_CUBES_PER_GEOMETRY) {
            diagnostics.add(identifier + ": cube count exceeds limit of "
                    + MAX_CUBES_PER_GEOMETRY + "; geometry truncated");
            int remaining = MAX_CUBES_PER_GEOMETRY;
            List<Bone> limited = new ArrayList<Bone>();
            for (Bone bone : bones) {
                if (remaining <= 0) {
                    limited.add(bone.withoutCubes());
                    continue;
                }
                int take = Math.min(remaining, bone.getCubes().size());
                limited.add(bone.withCubes(bone.getCubes().subList(0, take)));
                remaining -= take;
            }
            bones = limited;
        }

        return new Geometry(identifier, textureWidth, textureHeight,
                visibleBoundsWidth, visibleBoundsHeight, visibleBoundsOffset, bones);
    }

    private Bone parseBone(JsonObject object, String geometryId, int index,
                           List<String> diagnostics) {
        String name = string(object, "name");
        if (name == null || name.trim().isEmpty()) {
            diagnostics.add(geometryId + ": bones[" + index + "] has no name");
            return null;
        }
        String parent = string(object, "parent");
        double[] pivot = vector(object.get("pivot"), 3, new double[] {0, 0, 0},
                diagnostics, geometryId + "/" + name + " pivot");
        double[] rotation = vector(object.get("rotation"), 3, new double[] {0, 0, 0},
                diagnostics, geometryId + "/" + name + " rotation");
        double[] bindPoseRotation = vector(object.get("bind_pose_rotation"), 3,
                new double[] {0, 0, 0}, diagnostics,
                geometryId + "/" + name + " bind_pose_rotation");
        boolean mirror = bool(object, "mirror", false);
        boolean neverRender = bool(object, "neverRender", false);

        List<Cube> cubes = new ArrayList<Cube>();
        JsonElement cubesElement = object.get("cubes");
        if (cubesElement != null && cubesElement.isJsonArray()) {
            JsonArray array = cubesElement.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonElement cubeElement = array.get(i);
                if (!cubeElement.isJsonObject()) {
                    diagnostics.add(geometryId + "/" + name + ": cubes[" + i + "] is not an object");
                    continue;
                }
                Cube cube = parseCube(cubeElement.getAsJsonObject(),
                        geometryId + "/" + name + " cube[" + i + "]", diagnostics);
                if (cube != null) {
                    cubes.add(cube);
                }
            }
        } else if (cubesElement != null) {
            diagnostics.add(geometryId + "/" + name + ": cubes must be an array");
        }
        return new Bone(name, parent, pivot, rotation, bindPoseRotation,
                mirror, neverRender, cubes);
    }

    private Cube parseCube(JsonObject object, String label, List<String> diagnostics) {
        double[] origin = vector(object.get("origin"), 3, null, diagnostics, label + " origin");
        double[] size = vector(object.get("size"), 3, null, diagnostics, label + " size");
        if (origin == null || size == null) {
            diagnostics.add(label + ": skipped cube without valid origin and size");
            return null;
        }
        double inflate = number(object, "inflate", 0.0, diagnostics, label);
        boolean mirror = bool(object, "mirror", false);
        double[] pivot = vector(object.get("pivot"), 3, new double[] {0, 0, 0},
                diagnostics, label + " pivot");
        double[] rotation = vector(object.get("rotation"), 3, new double[] {0, 0, 0},
                diagnostics, label + " rotation");
        UV uv = parseUv(object.get("uv"), label, diagnostics);
        return new Cube(origin, size, inflate, mirror, pivot, rotation, uv);
    }

    private UV parseUv(JsonElement element, String label, List<String> diagnostics) {
        if (element == null) {
            return UV.none();
        }
        if (element.isJsonArray()) {
            double[] pair = vector(element, 2, null, diagnostics, label + " uv");
            return pair == null ? UV.none() : UV.box(pair[0], pair[1]);
        }
        if (!element.isJsonObject()) {
            diagnostics.add(label + ": uv must be an array or face object");
            return UV.none();
        }
        Map<String, UVFace> faces = new LinkedHashMap<String, UVFace>();
        JsonObject faceObject = element.getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : faceObject.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                diagnostics.add(label + ": ignored malformed UV face " + entry.getKey());
                continue;
            }
            JsonObject face = entry.getValue().getAsJsonObject();
            double[] faceUv = vector(face.get("uv"), 2, null, diagnostics,
                    label + " " + entry.getKey() + " uv");
            double[] uvSize = vector(face.get("uv_size"), 2, null, diagnostics,
                    label + " " + entry.getKey() + " uv_size");
            if (faceUv != null && uvSize != null) {
                faces.put(entry.getKey(), new UVFace(faceUv, uvSize));
            }
        }
        return UV.faces(faces);
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
    }

    private static int positiveInt(JsonObject object, String key, int fallback,
                                   List<String> diagnostics, String label) {
        double value = number(object, key, fallback, diagnostics, label);
        if (value <= 0 || value > Integer.MAX_VALUE || value != Math.rint(value)) {
            diagnostics.add(label + ": invalid " + key + "; using " + fallback);
            return fallback;
        }
        return (int) value;
    }

    private static double number(JsonObject object, String key, double fallback,
                                 List<String> diagnostics, String label) {
        JsonElement value = object.get(key);
        if (value == null) {
            return fallback;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            diagnostics.add(label + ": " + key + " must be numeric");
            return fallback;
        }
        double number = value.getAsDouble();
        if (Double.isNaN(number) || Double.isInfinite(number)) {
            diagnostics.add(label + ": " + key + " must be finite");
            return fallback;
        }
        return number;
    }

    private static double[] vector(JsonElement element, int length, double[] fallback,
                                   List<String> diagnostics, String label) {
        if (element == null) {
            return fallback == null ? null : fallback.clone();
        }
        if (!element.isJsonArray() || element.getAsJsonArray().size() != length) {
            diagnostics.add(label + " must contain " + length + " numbers");
            return fallback == null ? null : fallback.clone();
        }
        double[] values = new double[length];
        JsonArray array = element.getAsJsonArray();
        for (int i = 0; i < length; i++) {
            JsonElement value = array.get(i);
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                diagnostics.add(label + " must contain only numbers");
                return fallback == null ? null : fallback.clone();
            }
            values[i] = value.getAsDouble();
            if (Double.isNaN(values[i]) || Double.isInfinite(values[i])) {
                diagnostics.add(label + " values must be finite");
                return fallback == null ? null : fallback.clone();
            }
        }
        return values;
    }

    public static final class Result {
        private final List<Geometry> geometries;
        private final List<String> diagnostics;
        private Result(List<Geometry> geometries, List<String> diagnostics) {
            this.geometries = immutable(geometries);
            this.diagnostics = immutable(diagnostics);
        }
        public List<Geometry> getGeometries() { return geometries; }
        public List<String> getDiagnostics() { return diagnostics; }
    }

    public static final class Geometry {
        private final String identifier;
        private final int textureWidth, textureHeight;
        private final double visibleBoundsWidth, visibleBoundsHeight;
        private final double[] visibleBoundsOffset;
        private final List<Bone> bones;
        private Geometry(String identifier, int textureWidth, int textureHeight,
                         double visibleBoundsWidth, double visibleBoundsHeight,
                         double[] visibleBoundsOffset, List<Bone> bones) {
            this.identifier = identifier; this.textureWidth = textureWidth;
            this.textureHeight = textureHeight; this.visibleBoundsWidth = visibleBoundsWidth;
            this.visibleBoundsHeight = visibleBoundsHeight;
            this.visibleBoundsOffset = visibleBoundsOffset.clone(); this.bones = immutable(bones);
        }
        public String getIdentifier() { return identifier; }
        public int getTextureWidth() { return textureWidth; }
        public int getTextureHeight() { return textureHeight; }
        public double getVisibleBoundsWidth() { return visibleBoundsWidth; }
        public double getVisibleBoundsHeight() { return visibleBoundsHeight; }
        public double[] getVisibleBoundsOffset() { return visibleBoundsOffset.clone(); }
        public List<Bone> getBones() { return bones; }
    }

    public static final class Bone {
        private final String name, parent;
        private final double[] pivot, rotation, bindPoseRotation;
        private final boolean mirror, neverRender;
        private final List<Cube> cubes;
        private Bone(String name, String parent, double[] pivot, double[] rotation,
                     double[] bindPoseRotation, boolean mirror, boolean neverRender,
                     List<Cube> cubes) {
            this.name = name; this.parent = parent; this.pivot = pivot.clone();
            this.rotation = rotation.clone(); this.bindPoseRotation = bindPoseRotation.clone();
            this.mirror = mirror; this.neverRender = neverRender; this.cubes = immutable(cubes);
        }
        public String getName() { return name; }
        public String getParent() { return parent; }
        public double[] getPivot() { return pivot.clone(); }
        public double[] getRotation() { return rotation.clone(); }
        public double[] getBindPoseRotation() { return bindPoseRotation.clone(); }
        public boolean isMirror() { return mirror; }
        public boolean isNeverRender() { return neverRender; }
        public List<Cube> getCubes() { return cubes; }
        private Bone withCubes(List<Cube> values) {
            return new Bone(name, parent, pivot, rotation, bindPoseRotation, mirror, neverRender, values);
        }
        private Bone withoutCubes() { return withCubes(Collections.<Cube>emptyList()); }
    }

    public static final class Cube {
        private final double[] origin, size, pivot, rotation;
        private final double inflate;
        private final boolean mirror;
        private final UV uv;
        private Cube(double[] origin, double[] size, double inflate, boolean mirror,
                     double[] pivot, double[] rotation, UV uv) {
            this.origin = origin.clone(); this.size = size.clone(); this.inflate = inflate;
            this.mirror = mirror; this.pivot = pivot.clone(); this.rotation = rotation.clone();
            this.uv = uv;
        }
        public double[] getOrigin() { return origin.clone(); }
        public double[] getSize() { return size.clone(); }
        public double getInflate() { return inflate; }
        public boolean isMirror() { return mirror; }
        public double[] getPivot() { return pivot.clone(); }
        public double[] getRotation() { return rotation.clone(); }
        public UV getUv() { return uv; }
    }

    public static final class UV {
        private final boolean boxUv;
        private final double u, v;
        private final Map<String, UVFace> faces;
        private UV(boolean boxUv, double u, double v, Map<String, UVFace> faces) {
            this.boxUv = boxUv; this.u = u; this.v = v;
            this.faces = Collections.unmodifiableMap(new LinkedHashMap<String, UVFace>(faces));
        }
        private static UV none() { return new UV(false, 0, 0, Collections.<String, UVFace>emptyMap()); }
        private static UV box(double u, double v) { return new UV(true, u, v, Collections.<String, UVFace>emptyMap()); }
        private static UV faces(Map<String, UVFace> faces) { return new UV(false, 0, 0, faces); }
        public boolean isBoxUv() { return boxUv; }
        public double getU() { return u; }
        public double getV() { return v; }
        public Map<String, UVFace> getFaces() { return faces; }
    }

    public static final class UVFace {
        private final double[] uv, uvSize;
        private UVFace(double[] uv, double[] uvSize) {
            this.uv = uv.clone(); this.uvSize = uvSize.clone();
        }
        public double[] getUv() { return uv.clone(); }
        public double[] getUvSize() { return uvSize.clone(); }
    }

    private static <T> List<T> immutable(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<T>(values));
    }
}
