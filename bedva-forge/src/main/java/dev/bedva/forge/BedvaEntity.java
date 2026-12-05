package dev.bedva.forge;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;

/**
 * Temporary native entity shell for Bedrock entity identifiers.
 * Bedrock components are retained in Core and applied incrementally by
 * future component adapters; this shell deliberately avoids inventing them.
 */
public final class BedvaEntity extends Pig {
    public BedvaEntity(EntityType<? extends Pig> type, Level level) {
        super(type, level);
    }
}
