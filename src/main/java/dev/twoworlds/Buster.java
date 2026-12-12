package dev.twoworlds;
import net.minecraft.world.level.ClipContext;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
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
    protected void defineSynchedData(SynchedEntityData.Builder b){}
    protected double getDefaultGravity(){return 0;}
    public boolean canUsePortal(boolean passengers){return false;}
    static void fire(ServerPlayer owner,LivingEntity target){
        Buster shot=new Buster(TYPE.get(),owner.level());
        shot.setOwner(owner);
        Vec3 eye=owner.getEyePosition().add(0,-.27,0);
        Vec3 aim=target.getBoundingBox().getCenter();
        Vec3 from=eye.add(aim.subtract(eye).cross(new Vec3(0,1,0)).normalize().scale(.58));
        if(owner.level().clip(new ClipContext(eye,from,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,owner)).getType()!=HitResult.Type.MISS)from=eye;
        shot.setPos(from);
        shot.setDeltaMovement(aim.subtract(from).normalize().scale(1.18));
        owner.level().addFreshEntity(shot);
    }
    protected boolean canHitEntity(Entity e){
        return super.canHitEntity(e) && e instanceof LivingEntity && !(e instanceof Player)
            && getOwner()!=null && !getOwner().isAlliedTo(e);
    }
    public void tick(){
        if(!level().isClientSide && (tickCount>=20 || !(getOwner() instanceof ServerPlayer))){discard();return;}
        super.tick();
    }
    protected void onHit(HitResult hit){
        if(!(level() instanceof ServerLevel world))return;
        var at=hit.getLocation();
        if(hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity victim && getOwner() instanceof ServerPlayer p){
            if(victim.hurt(damageSources().thrown(this,p),24)){
                Vec3 dir=getDeltaMovement();
                victim.knockback(.78,-dir.x,-dir.z);
            }
        }
        setPos(at);
        Cues.at(this,Cues.HIT,.92f);
        world.sendParticles(ParticleTypes.SWEEP_ATTACK,at.x,at.y,at.z,1,0,0,0,0);
        world.sendParticles(ParticleTypes.DRAGON_BREATH,at.x,at.y,at.z,18,.24,.3,.24,.09);
        discard();
    }
}
