package dev.twoworlds;
import net.minecraft.world.level.ClipContext;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

final class Buster extends ThrowableProjectile {
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"twoworlds");
    static final DeferredHolder<EntityType<?>,EntityType<Buster>> TYPE=TYPES.register("rude_buster",()->
        EntityType.Builder.<Buster>of(Buster::new,MobCategory.MISC).sized(.48f,.48f)
            .clientTrackingRange(6).updateInterval(1).noSave().build("twoworlds:rude_buster"));
    static void register(IEventBus bus){TYPES.register(bus);}
    Buster(EntityType<? extends Buster> type, Level world){super(type,world);}
    static final EntityDataAccessor<Integer> STYLE=SynchedEntityData.defineId(Buster.class,EntityDataSerializers.INT);
    protected void defineSynchedData(SynchedEntityData.Builder b){b.define(STYLE,0);}
    protected double getDefaultGravity(){return 0;}
    public boolean canUsePortal(boolean passengers){return false;}
    int style(){return entityData.get(STYLE);}
    Skills skill=Skills.BUSTER;
    boolean ult,critical;
    int force,refund;float heal;
    final java.util.Set<Integer> pierced=new java.util.HashSet<>();
    static void fire(ServerPlayer owner,Skills type,boolean crit,int index){
        Buster shot=new Buster(TYPE.get(),owner.level());shot.setOwner(owner);
        shot.heal=Skills.healing(owner)/4.5f;
        if(type==Skills.BUSTER){
            shot.force=Growth.Perk.STEP.rank(owner);
            shot.refund=Growth.Perk.FOCUS.rank(owner);
        }
        shot.ult=Party.ultimate(owner);shot.skill=type;shot.critical=crit;
        int style=switch(type){case SLASH->1;case FIRE->2;case OK->3;default->0;};
        shot.entityData.set(STYLE,style+(shot.ult?4:0)+8*(index%2));
        Vec3 aim=owner.getLookAngle();
        shot.setPos(owner.getEyePosition().add(0,-.12,0));
        shot.setDeltaMovement(aim.scale(type==Skills.SLASH?(shot.ult?2.9:1.8):type==Skills.BUSTER?1.18:1.48));
        owner.level().addFreshEntity(shot);
    }
    protected boolean canHitEntity(Entity e){
        return super.canHitEntity(e) && e instanceof LivingEntity && !pierced.contains(e.getId()) &&
            (skill==Skills.OK || (!(e instanceof Player) && getOwner()!=null && !getOwner().isAlliedTo(e)));
    }
    public void tick(){
        if(!level().isClientSide && (tickCount>=32 || !(getOwner() instanceof ServerPlayer))){discard();return;}
        super.tick();
    }
    void strike(ServerPlayer p,LivingEntity v){
        if(skill==Skills.OK){v.heal(heal);return;}
        float damage=switch(skill){case BUSTER->ult?80:48;case FIRE->22;default->6;};
        if(skill==Skills.SLASH||skill==Skills.FIRE)v.invulnerableTime=0;
        if(v.hurt(damageSources().thrown(this,p),damage*(critical?1.5f:1))){
            if(skill==Skills.FIRE)v.igniteForSeconds(6);
            if(skill==Skills.BUSTER)v.knockback((ult?1.5:.85)+force*.15,-getDeltaMovement().x,-getDeltaMovement().z);
        }
    }
    protected void onHit(HitResult hit){
        if(!(level() instanceof ServerLevel world)||!(getOwner() instanceof ServerPlayer p))return;
        var at=hit.getLocation();
        if(skill==Skills.BUSTER&&ult){
            for(var v:world.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(4),this::canHitEntity))strike(p,v);
        }else if(hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity v){
            pierced.add(v.getId());strike(p,v);
        }
        world.sendParticles(skill==Skills.FIRE?ParticleTypes.FLAME:skill==Skills.OK?ParticleTypes.HAPPY_VILLAGER:ParticleTypes.DRAGON_BREATH,
            at.x,at.y,at.z,ult?26:10,.26,.32,.26,.08);
        if(skill==Skills.BUSTER && critical && hit instanceof EntityHitResult)Forms.gain(p,refund*3);
        if(skill==Skills.BUSTER)Cues.at(this,Cues.HIT,critical?1:.8f);
        if(skill!=Skills.SLASH||!ult||hit instanceof BlockHitResult)discard();
    }
    static boolean inferno(Player p){return p.getAttributeValue(Party.INFERNO)>0;}
    static int duration(Player p){return inferno(p)?180:44;}
    static int charge(Player p){return inferno(p)?12:6;}
    static double radius(Player p){return inferno(p)?3.5:.72;}
    static int reach(Player p){return inferno(p)?64:38;}

    static void beam(ServerPlayer p){
        boolean heavy=inferno(p);
        var eye=p.getEyePosition();var end=p.pick(reach(p),1,false).getLocation();
        Vec3 dir=p.getLookAngle();
        double r=radius(p),length=end.distanceTo(eye);
        var world=p.serverLevel();
        for(var v:world.getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(r),
                e->!(e instanceof Player)&&e.isAlive()&&!p.isAlliedTo(e))){
            Vec3 center=v.getBoundingBox().getCenter();
            double along=center.subtract(eye).dot(dir);
            if(along<0||along>length+v.getBbWidth()*.5)continue;
            Vec3 axis=eye.add(dir.scale(Math.min(length,along)));
            if(v.getBoundingBox().distanceToSqr(axis)>r*r || !p.hasLineOfSight(v))continue;
            v.hurt(p.damageSources().indirectMagic(p,p),heavy?68:24);
            v.igniteForSeconds(heavy?12:6);
            world.sendParticles(ParticleTypes.FLAME,center.x,center.y,center.z,heavy?16:5,.35,.6,.35,.045);
        }
    }
}
