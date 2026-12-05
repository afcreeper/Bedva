package dev.bedva.forge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.bedva.core.addon.BedrockAddonProcessor;
import dev.bedva.core.addon.BedrockBehaviorPackInterpreter;
import dev.bedva.core.resourcepack.BedrockEntityDefinitionInterpreter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts the currently-supported Bedrock definition subset into native
 * Forge registry entries. Unsupported components remain indexed in Core.
 */
public final class BedvaContentRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("bedva/content");
    private static final Map<ResourceLocation, Block> BLOCKS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, EntityType<BedvaEntity>> ENTITIES =
            new LinkedHashMap<>();
    private static final Map<ResourceLocation, JsonObject> BLOCK_DEFINITIONS =
            new LinkedHashMap<>();
    private static final Map<ResourceLocation, JsonObject> ITEM_DEFINITIONS =
            new LinkedHashMap<>();
    private static final Map<ResourceLocation, BedrockEntityDefinitionInterpreter.EntityDefinition>
            ENTITY_DEFINITIONS = new LinkedHashMap<>();

    private BedvaContentRegistry() { }

    static synchronized void prepare(BedrockAddonProcessor.DirectoryResult result) {
        BLOCK_DEFINITIONS.clear();
        ITEM_DEFINITIONS.clear();
        ENTITY_DEFINITIONS.clear();
        if (result == null) return;

        for (BedrockAddonProcessor.ImportedAddon addon : result.getAddons()) {
            for (BedrockAddonProcessor.PackResult pack : addon.getResult().getPacks()) {
                BedrockBehaviorPackInterpreter.Result behavior = pack.getBehavior();
                if (behavior == null) continue;

                for (BedrockBehaviorPackInterpreter.Definition definition :
                        behavior.getDefinitions(BedrockBehaviorPackInterpreter.DefinitionType.BLOCK)) {
                    addDefinition(BLOCK_DEFINITIONS, definition.getIdentifier(),
                            definition.getRawDefinition(), definition.getSourcePath());
                }
                for (BedrockBehaviorPackInterpreter.Definition definition :
                        behavior.getDefinitions(BedrockBehaviorPackInterpreter.DefinitionType.ITEM)) {
                    addDefinition(ITEM_DEFINITIONS, definition.getIdentifier(),
                            definition.getRawDefinition(), definition.getSourcePath());
                }
                for (BedrockEntityDefinitionInterpreter.EntityDefinition entity :
                        behavior.getEntities()) {
                    ResourceLocation id = customId(entity.getIdentifier(), entity.getSourcePath());
                    if (id != null && !ENTITY_DEFINITIONS.containsKey(id)) {
                        ENTITY_DEFINITIONS.put(id, entity);
                    }
                }
            }
        }

        LOGGER.info("Prepared {} Bedrock entity, {} block, and {} item definition(s).",
                ENTITY_DEFINITIONS.size(), BLOCK_DEFINITIONS.size(), ITEM_DEFINITIONS.size());
    }

    private static void addDefinition(Map<ResourceLocation, JsonObject> target, String rawId,
            JsonObject json, String source) {
        ResourceLocation id = customId(rawId, source);
        if (id == null) return;
        if (target.putIfAbsent(id, json) != null) {
            LOGGER.warn("Duplicate Bedrock identifier {}; keeping the first definition.", id);
        }
    }

    private static ResourceLocation customId(String rawId, String source) {
        if (rawId == null || rawId.isBlank()) {
            LOGGER.warn("Skipping definition without an identifier: {}", source);
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        if (id == null || "minecraft".equals(id.getNamespace())) {
            LOGGER.warn("Skipping invalid or reserved Bedrock identifier '{}' from {}.",
                    rawId, source);
            return null;
        }
        return id;
    }

    public static synchronized void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.BLOCKS)) {
            event.register(ForgeRegistries.Keys.BLOCKS, helper -> {
                BLOCK_DEFINITIONS.forEach((id, json) -> {
                    JsonObject block = BedrockBehaviorPackInterpreter.unwrap(
                            json, BedrockBehaviorPackInterpreter.DefinitionType.BLOCK);
                    Block value = new Block(BlockBehaviour.Properties.of().strength(
                            readBlockHardness(block), readBlockResistance(block)));
                    helper.register(id, value);
                    BLOCKS.put(id, value);
                });
            });
        } else if (event.getRegistryKey().equals(ForgeRegistries.Keys.ITEMS)) {
            event.register(ForgeRegistries.Keys.ITEMS, helper -> {
                BLOCKS.forEach((id, block) ->
                        helper.register(id, new BlockItem(block, new Item.Properties())));

                ITEM_DEFINITIONS.forEach((id, json) -> {
                    if (BLOCKS.containsKey(id)) return;
                    JsonObject item = BedrockBehaviorPackInterpreter.unwrap(
                            json, BedrockBehaviorPackInterpreter.DefinitionType.ITEM);
                    helper.register(id, new Item(new Item.Properties().stacksTo(readStackSize(item))));
                });
            });
        } else if (event.getRegistryKey().equals(ForgeRegistries.Keys.ENTITY_TYPES)) {
            event.register(ForgeRegistries.Keys.ENTITY_TYPES, helper -> {
                ENTITY_DEFINITIONS.forEach((id, definition) -> {
                    float width = readEntityDimension(definition, "width", 0.9f);
                    float height = readEntityDimension(definition, "height", 1.3f);
                    EntityType<BedvaEntity> type = EntityType.Builder
                            .of(BedvaEntity::new, MobCategory.CREATURE)
                            .sized(width, height)
                            .clientTrackingRange(8)
                            .build(id.toString());
                    helper.register(id, type);
                    ENTITIES.put(id, type);
                });
            });
        }
    }

    public static synchronized void onEntityAttributes(EntityAttributeCreationEvent event) {
        AttributeSupplier attributes = Pig.createAttributes().build();
        ENTITIES.values().forEach(type -> event.put(type, attributes));
    }

    public static synchronized void addCreativeContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.BUILDING_BLOCKS)) {
            BLOCKS.keySet().forEach(id -> acceptRegisteredItem(event, id));
        } else if (event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) {
            ITEM_DEFINITIONS.keySet().forEach(id -> {
                if (!BLOCKS.containsKey(id)) acceptRegisteredItem(event, id);
            });
        }
    }

    private static void acceptRegisteredItem(BuildCreativeModeTabContentsEvent event, ResourceLocation id) {
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item != null && item != net.minecraft.world.item.Items.AIR) event.accept(item);
    }

    public static synchronized Map<ResourceLocation, EntityType<BedvaEntity>> getEntityTypes() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(ENTITIES));
    }

    public static synchronized List<String> getContentSummary() {
        List<String> lines = new ArrayList<>();
        lines.add("Entities registered: " + ENTITIES.size());
        lines.add("Blocks registered: " + BLOCKS.size());
        lines.add("Custom item definitions: " + ITEM_DEFINITIONS.size());
        lines.add("Entity appearance: temporary pig model.");
        lines.add("Bedrock components, geometry, textures and animations are not mapped yet.");
        return Collections.unmodifiableList(lines);
    }

    private static float readBlockHardness(JsonObject json) {
        JsonObject components = object(json, "components");
        JsonObject mining = object(components, "minecraft:destructible_by_mining");
        return clamp(number(mining, "seconds_to_destroy", 1.5f), 0.0f, 100.0f);
    }

    private static float readBlockResistance(JsonObject json) {
        JsonObject components = object(json, "components");
        JsonObject explosion = object(components, "minecraft:destructible_by_explosion");
        return clamp(number(explosion, "explosion_resistance", 6.0f), 0.0f, 3600000.0f);
    }

    private static int readStackSize(JsonObject json) {
        JsonObject components = object(json, "components");
        if (components == null) return 64;
        JsonElement stack = components.get("minecraft:max_stack_size");
        if (stack == null) return 64;
        if (stack.isJsonPrimitive() && stack.getAsJsonPrimitive().isNumber()) {
            return Math.max(1, Math.min(99, stack.getAsInt()));
        }
        if (stack.isJsonObject()) {
            JsonElement value = stack.getAsJsonObject().get("value");
            if (value != null && value.isJsonPrimitive()
                    && value.getAsJsonPrimitive().isNumber()) {
                return Math.max(1, Math.min(99, value.getAsInt()));
            }
        }
        return 64;
    }

    private static float readEntityDimension(
            BedrockEntityDefinitionInterpreter.EntityDefinition definition, String key, float fallback) {
        JsonElement element = definition.getComponents().get("minecraft:collision_box");
        if (element == null || !element.isJsonObject()) return fallback;
        JsonElement dimension = element.getAsJsonObject().get(key);
        if (dimension == null || !dimension.isJsonPrimitive()
                || !dimension.getAsJsonPrimitive().isNumber()) return fallback;
        return clamp(dimension.getAsFloat(), 0.1f, 16.0f);
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (parent == null) return null;
        JsonElement value = parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private static float number(JsonObject parent, String key, float fallback) {
        if (parent == null) return fallback;
        JsonElement value = parent.get(key);
        return value != null && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isNumber() ? value.getAsFloat() : fallback;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
