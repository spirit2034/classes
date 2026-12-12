package dev.twoworlds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.tags.DamageTypeTags;

enum Skills {
    CHECK(0,10), DEFEND(-16,120), SLASH(25,32), BUSTER(50,60), HEAL(32,60), THROW(20,50), DODGE(0,30);
    final int cost, cooldown;
    Skills(int cost,int cooldown){this.cost=cost;this.cooldown=cooldown;}
    String key(){return "key.twoworlds."+name().toLowerCase(java.util.Locale.ROOT);}
    record Cast(int id,int targetId) implements CustomPacketPayload {
        Cast(int id){this(id,0);}
        static final Type<Cast> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("twoworlds","cast"));
        public Type<Cast> type(){return TYPE;}
    }
    static void register(IEventBus bus){
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("4").playToServer(Cast.TYPE,
            net.minecraft.network.codec.StreamCodec.composite(ByteBufCodecs.VAR_INT,Cast::id,ByteBufCodecs.VAR_INT,Cast::targetId,Cast::new),(m,c)->{
                if(m.id>=0 && m.id<values().length && c.player() instanceof ServerPlayer p) values()[m.id].cast(p,m.targetId);
            }));
        NeoForge.EVENT_BUS.addListener(Skills::protect);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p && active(p,"landing")){
                timer(p,"landing",0);
                e.setDamageMultiplier(0);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e)->{
            if(e.getEntity() instanceof ServerPlayer p && active(p,"landing") &&
                !active(p,"launch") && (p.onGround() || p.isInWater() || p.isFallFlying()))
                timer(p,"landing",0);
        });
    }
    static boolean active(ServerPlayer p,String name){
        return p.getPersistentData().getLong("twoworlds."+name)>p.level().getGameTime();
    }
    static void timer(ServerPlayer p,String name,int ticks){
        p.getPersistentData().putLong("twoworlds."+name,p.level().getGameTime()+ticks);
    }
    static void protect(LivingIncomingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer soul && Motion.of(soul)==Motion.SOUL &&
            !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)){e.setCanceled(true); return;}
        if(!(e.getEntity() instanceof ServerPlayer p) || !Forms.dark(p) || e.getSource().getEntity()==null ||
            e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if(active(p,"evade")){
            e.setCanceled(true);
            if(!active(p,"reward")){
                var tp=p.getAttribute(Forms.TP);
                tp.setBaseValue(Math.min(100,tp.getBaseValue()+8));
                timer(p,"reward",10);
            }
        } else if(active(p,"guard")) e.setAmount(e.getAmount()*(.5f-.05f*Growth.Perk.GUARD.rank(p)));
    }
    private void cast(ServerPlayer p,int targetId){
        if(!p.isAlive() || p.isSpectator() || !Forms.dark(p) || active(p,"busy") ||
           active(p,name()) || p.getPersistentData().getInt("twoworlds_transition")>0) return;
        var tp=p.getAttribute(Forms.TP);
        if(tp.getBaseValue()<cost){
            Cues.personal(p,Cues.UNAVAILABLE,.32f);
            timer(p,"busy",6);
            p.displayClientMessage(Component.literal("TP  "+(int)tp.getBaseValue()+" / "+cost),true);
            return;
        }
        var world=p.serverLevel();
        var eye=p.getEyePosition();
        var aim=p.getLookAngle();
        double range=switch(this){case SLASH,THROW->4;case HEAL->8;default->18;};
        var end=p.pick(range,1,false).getLocation();
        var hit=ProjectileUtil.getEntityHitResult(p,eye,end,p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
            a->a instanceof LivingEntity && a.isPickable() && !a.isSpectator() && a.isAlive(),eye.distanceToSqr(end));
        LivingEntity target=hit==null?null:(LivingEntity)hit.getEntity();
        switch(this){
            case CHECK -> {
                if(target==null)return;
                p.getAttribute(Forms.TARGET).setBaseValue(target.getId());
            }
            case DEFEND -> {
                timer(p,"guard",30);

            }
            case DODGE -> {
                if(!p.onGround() || p.isPassenger())return;
                Vec3 v=p.getDeltaMovement().multiply(1,0,1);
                if(v.lengthSqr()<.001)v=aim.multiply(-1,0,-1);
                p.setDeltaMovement(v.normalize().scale(.86).add(0,.13,0));
                p.hurtMarked=true;
                timer(p,"evade",6);
            }
            case HEAL -> {
                var ally=target instanceof ServerPlayer other && p.isAlliedTo(other)?other:p;
                if(ally.getHealth()>=ally.getMaxHealth())return;
                lock(p,ally);
                
            }
            case THROW -> {
                if(targetId!=0 && !(world.getEntity(targetId) instanceof ServerPlayer))return;
                var ally=targetId==0?p:(ServerPlayer)world.getEntity(targetId);
                if(!ally.isAlive() || ally.isSpectator() || ally.distanceTo(p)>4 || !p.hasLineOfSight(ally))return;
                if(ally!=p && !ally.isShiftKeyDown()){
                    p.displayClientMessage(Component.translatable("twoworlds.consent"),true);
                    return;
                }
                if(!ally.onGround() || ally.isPassenger())return;
                lock(p,ally);
                p.getAttribute(Forms.TARGET).setBaseValue(ally.getId());
                var data=p.getPersistentData();
                data.putDouble("twoworlds.x",aim.x);
                data.putDouble("twoworlds.y",aim.y);
                data.putDouble("twoworlds.z",aim.z);
            }
            case SLASH,BUSTER -> {
                if(target==null || target instanceof net.minecraft.world.entity.player.Player || p.isAlliedTo(target))return;
                lock(p,target);
            }
        }
        tp.setBaseValue(Math.clamp(tp.getBaseValue()-cost,0,100));
        Growth.start(p,name(),cooldown-(this==DODGE?3*Growth.Perk.STEP.rank(p):0));
        Motion motion=Motion.valueOf(name());
        Motion.begin(p,motion);
        timer(p,"busy",motion.length);
    }
    static void lock(ServerPlayer p,LivingEntity ally){
        p.getPersistentData().putUUID("twoworlds.target",ally.getUUID());
    }
    static void resolve(ServerPlayer p, Motion clip, int tick){
        if(clip==Motion.SLASH && (tick==3 || tick==14))Cues.at(p,Cues.SLASH,.77f);
        if(clip==Motion.HEAL && tick==6)Cues.at(p,Cues.SPELLCAST,.64f);
        if(clip==Motion.BUSTER && tick==17) Cues.at(p,Cues.SWING,.75f);
        if(!((clip==Motion.SLASH && (tick==6||tick==17)) || (clip==Motion.BUSTER && tick==20) ||
            (clip==Motion.THROW && tick==12) || (clip==Motion.HEAL && tick==19)))return;
        var data=p.getPersistentData();
        if(!data.hasUUID("twoworlds.target"))return;
        var level=p.serverLevel();
        var entity=level.getEntity(data.getUUID("twoworlds.target"));
        if(clip==Motion.HEAL){
            var ally=entity instanceof ServerPlayer other && other.isAlive() && !other.isSpectator() &&
                other.distanceTo(p)<=9 && p.isAlliedTo(other) && p.hasLineOfSight(other)?other:p;
            ally.heal(30+5*Growth.Perk.PRAYER.rank(p));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,ally.getX(),ally.getY()+1,ally.getZ(),14,.4,.6,.4,.01);
            return;
        }
        if(!(entity instanceof LivingEntity target) || !target.isAlive() || target.isSpectator() || !p.hasLineOfSight(target))return;
        if(clip==Motion.THROW){
            if(!(target instanceof ServerPlayer ally) || ally.distanceTo(p)>4 || !ally.onGround() ||
                ally.isPassenger() || (ally!=p && !ally.isShiftKeyDown())){
                var tp=p.getAttribute(Forms.TP);
                tp.setBaseValue(Math.min(100,tp.getBaseValue()+THROW.cost));
                return;
            }
            var aim=new Vec3(data.getDouble("twoworlds.x"),data.getDouble("twoworlds.y"),data.getDouble("twoworlds.z"));
            ally.setDeltaMovement(Motion.launch(aim));
            ally.hurtMarked=true;
            ally.fallDistance=0;
            timer(ally,"landing",100);
            timer(ally,"launch",3);
            Cues.at(ally,Cues.JUMP,.65f);
        }else{
            if(p.isAlliedTo(target) || target instanceof net.minecraft.world.entity.player.Player)return;
            if(clip==Motion.BUSTER){
                if(target.distanceTo(p)<=19)Buster.fire(p,target);
                return;
            }
            if(target.distanceTo(p)>5.5)return;
            var center=target.getBoundingBox().getCenter();
            var side=center.subtract(p.getEyePosition()).cross(new Vec3(0,1,0)).normalize();
            target.hurt(p.damageSources().playerAttack(p),7);
            for(int i=-8;i<=8;i++){
                var point=center.add(side.scale(i*.08)).add(0,(tick==6?1:-1)*i*.08,0);
                level.sendParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,0,0,0,0);
            }
        }
    }
}
