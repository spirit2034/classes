package dev.twoworlds;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

final class Cues {
    private static final DeferredRegister<SoundEvent> EVENTS =
        DeferredRegister.create(Registries.SOUND_EVENT, "twoworlds");
    static final Supplier<SoundEvent> SWING = add("rudebuster_swing");
    static final Supplier<SoundEvent> HIT = add("rudebuster_hit");
    static final Supplier<SoundEvent> GRAZE = add("graze");
    static final Supplier<SoundEvent> CRITICAL = add("criticalswing");
    static final Supplier<SoundEvent> UNAVAILABLE = add("cantselect");

    private static Supplier<SoundEvent> add(String name) {
        return EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("twoworlds",name)));
    }
    static void register(IEventBus bus) { EVENTS.register(bus); }

    static void at(Entity source, Supplier<SoundEvent> cue, float volume) {
        source.level().playSound(null,source.getX(),source.getEyeY(),source.getZ(),
            cue.get(),SoundSource.PLAYERS,volume,1f);
    }
    static void personal(ServerPlayer owner, Supplier<SoundEvent> cue, float volume) {
        owner.playNotifySound(cue.get(),SoundSource.PLAYERS,volume,1f);
    }
}
