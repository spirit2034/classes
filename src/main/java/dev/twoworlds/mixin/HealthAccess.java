package dev.twoworlds.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface HealthAccess {
    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> health(){throw new AssertionError();}
}
