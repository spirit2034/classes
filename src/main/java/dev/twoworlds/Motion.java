package dev.twoworlds;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

public enum Motion {
    IDLE(0),CHECK(12),DEFEND(30),SLASH(25),BUSTER(40),HEAL(36),THROW(24),DODGE(10),SHIFT(20),SOUL(240),CUT(10),PARRY(8),FALL(16),ULT(60),BEAM(180),HOLD(400);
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
    static Vec3 launch(Vec3 aim,int power){
        return aim.multiply(1,0,1).normalize().scale(.65+power*.24).add(0,.55+Math.max(0,aim.y)*.88+power*.043,0);
    }
    static void death(LivingDeathEvent e){Party.death(e);}
    static void tick(ServerPlayer p){
        Motion clip=of(p);
        int t=(int)age(p);
        if(clip==SOUL){
            p.clearFire();p.fallDistance=0;p.setAirSupply(p.getMaxAirSupply());
            if(t==30)Cues.at(p,Cues.BREAK1,.8f);
            if(t==120)Cues.at(p,Cues.BREAK2,.8f);
            if(t==161)Cues.at(p,Cues.BREAK2_REVERSE,.8f);
            if(t==181)Cues.at(p,Cues.BREAK1_REVERSE,.8f);
            if(t==45||t==69||t==93||t==172||t==190)sound(p,SoundEvents.WARDEN_HEARTBEAT,.65f,1.25f);
            if(t>=195 && p.getHealth()<p.getMaxHealth()*.5f)p.setHealth(p.getMaxHealth()*.5f);
        }else Skills.resolve(p,clip,t);
    }
    static void sound(ServerPlayer p,SoundEvent s,float v,float pitch){
        p.level().playSound(null,p.blockPosition(),s,SoundSource.PLAYERS,v,pitch);
    }
}
