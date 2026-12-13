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
    static final Supplier<SoundEvent> ORANGE=add("bloom_jaorange"),ORANGE_ALT=add("bloom_jaorange_alt"),
        SHOT=add("bloom_shot"),BYE=add("bloom_bye");
    static final Supplier<SoundEvent> SAN=add("bloom_sanfran");
    static final Supplier<SoundEvent> SWING = add("rudebuster_swing");
    static final Supplier<SoundEvent> HIT = add("rudebuster_hit");
    static final Supplier<SoundEvent> GRAZE = add("graze");
    static final Supplier<SoundEvent> CRITICAL = add("criticalswing");
    static final Supplier<SoundEvent> UNAVAILABLE = add("cantselect");

    static final Supplier<SoundEvent> BREAK1 = add("break1");
    static final Supplier<SoundEvent> BREAK2 = add("break2");
    static final Supplier<SoundEvent> BREAK2_REVERSE = add("break2_reverse");
    static final Supplier<SoundEvent> BREAK1_REVERSE = add("break1_reverse");
    static final Supplier<SoundEvent> SPELLCAST = add("spellcast");
    static final Supplier<SoundEvent> HURT1 = add("hurt1");
    static final Supplier<SoundEvent> JUMP = add("jump");
    static final Supplier<SoundEvent> SLASH = add("swing");
    static final Supplier<SoundEvent> WING = add("wing");
    static final Supplier<SoundEvent> B = add("b");
    static final Supplier<SoundEvent> MUSIC=add("destiny");
    static final Supplier<SoundEvent> BEAM=add("laz_c");
    static final Supplier<SoundEvent> FIRE=add("bomb");
    static final Supplier<SoundEvent> REVIVE=add("magicsprinkle");
    static final Supplier<SoundEvent> SHINE=add("great_shine");
    static final Supplier<SoundEvent> GUARD=add("equip");
    static final Supplier<SoundEvent> CHECK=add("select");
    static final Supplier<SoundEvent> POWER=add("power");
    static final Supplier<SoundEvent> GRAB=add("grab");
    static final java.util.List<Supplier<SoundEvent>> BLOOM=java.util.List.of(
        add("bloom_jarona1"),
        add("bloom_jarona2"),
        add("bloom_jarona3"),
        add("bloom_jarona4"),
        add("bloom_last_jarona"),
        add("bloom_omega_flowery"),
        add("bloom_itsmeflowery"),
        add("bloom_petalwarp"),
        add("bloom_flowery_joined"),
        add("bloom_flowerspwn1"),
        add("bloom_flowery_coin_big"),
        add("bloom_bounceflower"),
        add("bloom_petaldrain"),
        add("bloom_flowery_clash_cymbal"),
        add("bloom_petal_recover"));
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
