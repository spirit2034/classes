package dev.twoworlds;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

public enum Motion {
    IDLE(0),CHECK(12),DEFEND(30),SLASH(25),BUSTER(40),HEAL(36),THROW(24),DODGE(10),SHIFT(20),SOUL(160),CUT(10),PARRY(8);
    public final int length;
    Motion(int length){this.length=length;}
    private static final Motion[] ALL=values();
    // One synced value contains the start tick and the four-bit clip index.
    static void begin(ServerPlayer p,Motion clip){
        if(clip==SHIFT)Cues.at(p,Cues.B,.52f);
        if(clip==DODGE)Cues.at(p,Cues.WING,.52f);
        p.getAttribute(Forms.CLIP).setBaseValue(p.level().getGameTime()*16L+clip.ordinal());
    }
    public static float age(Player p){
        return p.level().getGameTime()-((long)p.getAttributeValue(Forms.CLIP)>>>4);
    }
    public static Motion of(Player p){
        int i=(int)((long)p.getAttributeValue(Forms.CLIP)&15);
        return i<ALL.length && age(p)<ALL[i].length?ALL[i]:IDLE;
    }
    static Vec3 launch(Vec3 aim){
        return aim.multiply(1,0,1).normalize().scale(1.05).add(0,.68+Math.max(0,aim.y)*.45,0);
    }
    static void death(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || !Forms.enabled(p) || Skills.active(p,"soulCooldown") || p.isSpectator())return;
        e.setCanceled(true);
        p.setHealth(1);
        p.stopRiding();
        p.stopUsingItem();
        p.clearFire();
        p.getPersistentData().putInt("twoworlds_transition",0);

        Skills.timer(p,"busy",160);
        Growth.start(p,"soulCooldown",6000);
        begin(p,SOUL);
    }
    static void tick(ServerPlayer p){
        Motion clip=of(p);
        if(clip==IDLE)return;
        int t=(int)age(p);
        if(clip!=SOUL){Skills.resolve(p,clip,t);return;}
        p.setDeltaMovement(0,Math.min(p.getDeltaMovement().y,0),0);
        p.hurtMarked=true;
        p.fallDistance=0;
        p.clearFire();
        p.setAirSupply(p.getMaxAirSupply());
        if(t==30||t==46||t==62||t==115||t==127)
            sound(p,SoundEvents.WARDEN_HEARTBEAT,.65f,1.25f);
        if(t==20)Cues.at(p,Cues.BREAK1,.8f);
        if(t==80)Cues.at(p,Cues.BREAK2,.8f);
        if(t==105)Cues.at(p,Cues.BREAK2_REVERSE,.8f);
        if(t==119)Cues.at(p,Cues.BREAK1_REVERSE,.8f);
        if(t==130){
            p.setHealth(Math.max(1,p.getMaxHealth()*.5f));

        }
    }
    static void sound(ServerPlayer p,SoundEvent s,float v,float pitch){
        p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,v,pitch);
    }
}
