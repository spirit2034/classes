package dev.twoworlds;

import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import static dev.twoworlds.Bloom.*;

final class Petal extends Entity {
    static final DeferredHolder<EntityType<?>,EntityType<Petal>> TYPE=Buster.TYPES.register("petal",()->
        EntityType.Builder.<Petal>of(Petal::new,MobCategory.MISC).sized(.24f,.24f)
            .clientTrackingRange(5).updateInterval(1).noSave().build("twoworlds:petal"));
    static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(Petal.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(Petal.class,EntityDataSerializers.INT);
    static void init(){}
    Petal(EntityType<? extends Petal> type,Level level){super(type,level);noPhysics=true;}
    protected void defineSynchedData(SynchedEntityData.Builder b){b.define(KIND,0);b.define(OWNER,0);}
    protected void readAdditionalSaveData(CompoundTag n){}
    protected void addAdditionalSaveData(CompoundTag n){}
    int kind(){return entityData.get(KIND);}
    int owner(){return entityData.get(OWNER);}
    static Petal spawn(ServerPlayer p,int kind,Vec3 at,Vec3 vel){
        var e=new Petal(TYPE.get(),p.level());
        e.entityData.set(KIND,kind);e.entityData.set(OWNER,p.getId());
        e.setPos(at);e.setDeltaMovement(vel);p.level().addFreshEntity(e);return e;
    }
    static boolean seal(ServerPlayer p){
        Vec3 at=clip(p,p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(12)));
        var q=at.add(0,.15,0);
        var ground=clip(p,q,q.add(0,-15,0));
        if(q.y-ground.y>14.99)return false;
        spawn(p,3,ground.add(0,.055,0),Vec3.ZERO);return true;
    }
    boolean inside(LivingEntity v){
        return Math.abs(v.getY()-getY())<3&&position().subtract(v.position()).horizontalDistanceSqr()<=30.25;
    }
    static Vec3 flank(Player p,int id,Vec3 at){
        return at.add(Vec3.directionFromRotation(0,p.getYRot()+90).scale(id%2==0?-1.48:1.48)).add(0,.34,0);
    }
    static void orange(ServerPlayer p){
        Vec3 a=flank(p,4,p.position()).add(0,.7,0);
        Vec3 target=aim(p,p.getEyePosition(),p.getLookAngle()).pos();
        var e=spawn(p,4,a,Vec3.ZERO);e.direction=target.subtract(a).normalize();
    }
    Vec3 direction;
    boolean returning;
    void rush(ServerPlayer p){
        if(tickCount<=5){ring(p,position(),0xffefca,.55,6);return;}
        if(tickCount>=16)returning=true;
        if(returning){
            Vec3 to=flank(p,4,p.position()).add(0,.7,0).subtract(position());
            if(to.length()<1.35){discard();return;}
            setDeltaMovement(to.normalize().scale(1.45));
            setPos(position().add(getDeltaMovement()));return;
        }
        Vec3 end=position().add(direction.scale(1.65));
        var hit=trace(p,position(),end,.68);
        setDeltaMovement(direction.scale(1.65));setPos(hit.pos());
        if(hit.mob()!=null||hit.pos().distanceToSqr(end)>.01){
            if(hit.mob()!=null)hit.mob().hurt(p.damageSources().playerAttack(p),18);
            ring(p,position(),0xffb548,.7,14);returning=true;
        }
        dust(p,position(),0xff8438,1.7f);
    }
    void egg(ServerPlayer p){
        if(tickCount<12)setDeltaMovement(getDeltaMovement().add(0,-.038,0));
        else{
            Player target=level().getEntitiesOfClass(Player.class,getBoundingBox().inflate(18),
                v->v.isAlive()&&!v.isSpectator()&&(p==v||p.isAlliedTo(v))&&v.getHealth()<v.getMaxHealth())
                .stream().min(java.util.Comparator.comparingDouble(v->v.getHealth()/v.getMaxHealth())).orElse(p);
            Vec3 to=target.position().add(0,1,0).subtract(position());
            if(to.length()<.85){
                target.heal(3);ring(p,position(),0xacf36c,.45,9);discard();return;
            }
            setDeltaMovement(getDeltaMovement().lerp(to.normalize().scale(.67),.36));
        }
        setPos(position().add(getDeltaMovement()));
    }
    public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(!(level().getEntity(owner()) instanceof ServerPlayer p)||!on(p)||!p.isAlive()||
            tickCount>switch(kind()){case 3->200;case 5->45;case 6->90;case 7->17;default->38;}){
            discard();return;
        }
        switch(kind()){
            case 2->{
                Vec3 end=position().add(getDeltaMovement());
                var h=trace(p,position(),end,.22);
                setPos(h.pos());
                if(h.mob()!=null){
                    h.mob().invulnerableTime=0;
                    h.mob().hurt(damageSources().thrown(this,p),3);
                }
                if(h.mob()!=null||end.distanceToSqr(h.pos())>.001){ring(p,position(),colors[2],.23,5);discard();}
            }
            case 3->{
                if(tickCount%20==0)for(var v:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(6,3,6),v->foe(p,v)&&inside(v)))
                    Salon.waterHit(p,v,1.5f);
            }
            case 4->rush(p);
            case 5->{
                if(tickCount%6==0&&tickCount<=36){
                    double a=tickCount*Math.PI/18;
                    spawn(p,6,position(),new Vec3(.33*Math.cos(a),.32,.33*Math.sin(a)));
                }
            }
            case 6->egg(p);
        }
    }
}
