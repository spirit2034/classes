package dev.twoworlds;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.world.effect.*;
import org.joml.Vector3f;
import static dev.twoworlds.Salon.*;

final class Bloom {
    static Holder<Attribute> field(String key){return Growth.stat("flower_"+key,1L<<52);}
    static final Holder<Attribute> ENABLE=field("class"),PAIR=field("pair"),START=field("start"),
        MOVE=field("move"),OMEGA=field("omega"),METER=field("pollen");
    static final List<Holder<Attribute>> clocks=java.util.stream.IntStream.range(0,10).mapToObj(i->field("cd"+i)).toList();
    static final int[] colors={0x589bff,0xffd449,0x50f9ef,0xcd74ff,0xff722d,0x82ee60,0x397dff,0xffb344,0xfff6a3,0xffffff};
    static final int[] costs={85,55,75,100,90,150,34,20,400,9};
    static final int[] lengths={18,14,17,21,19,22,14,11,26,9};
    static void init(){
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
            (net.neoforged.neoforge.event.entity.living.LivingDeathEvent e)->{
                if(e.getEntity() instanceof ServerPlayer p&&on(p)){
                    set(p,START,0);set(p,OMEGA,0);clearSeeds(p);
                }
            });
    }
    static boolean on(Player p){return val(p,ENABLE)>0;}
    static boolean omega(Player p){return age(p,OMEGA)<400;}
    static int move(Player p){return (int)val(p,MOVE);}
    static int left(Player p,int i){return (int)Math.max(0,val(p,clocks.get(i))-now(p));}
    static void choose(ServerPlayer p,boolean yes){
        if(on(p)==yes)return;
        set(p,ENABLE,yes?1:0);set(p,START,0);set(p,OMEGA,0);set(p,PAIR,0);
        clearSeeds(p);
        if(yes)Cues.personal(p,Cues.BLOOM.get(6),.7f);
    }
    static void charge(ServerPlayer p,int n){
        if(!omega(p))set(p,METER,Math.min(100,val(p,METER)+n));
    }
    static void cast(ServerPlayer p,int key){
        if(!on(p)||p.isSpectator()||!p.isAlive()||p.isPassenger()||key<0||key>5)return;
        int t=age(p,START),old=move(p);
        if(t<lengths[old])return;
        int i=switch(key){case 0->6;case 1->7;case 2->8;case 3->9;default->(int)val(p,PAIR)*2+key-4;};
        if(left(p,i)>0||((i<6||i==9)&&!omega(p))||(i==8&&val(p,METER)<100))return;
        set(p,MOVE,i);set(p,START,now(p));set(p,clocks.get(i),now(p)+costs[i]);
        if(i==8){set(p,OMEGA,now(p));set(p,PAIR,0);set(p,METER,0);}
        if(i==9)set(p,PAIR,(val(p,PAIR)+1)%3);
        if(i!=6)Cues.at(p,Cues.BLOOM.get(new int[]{9,10,11,12,13,14,0,7,5,8}[i]),.68f);
    }
    static void dust(ServerPlayer p,Vec3 v,int rgb,float size){
        var color=new Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f);
        p.serverLevel().sendParticles(new DustParticleOptions(color,size),v.x,v.y,v.z,1,0,0,0,0);
    }
    static void ring(ServerPlayer p,Vec3 at,int c,double r,int n){
        for(int k=0;k<n;k++){
            double a=k*2*Math.PI/n;
            dust(p,at.add(r*Math.cos(a),.14*Math.sin(6*a),r*Math.sin(a)),c,.93f);
        }
    }
    static List<LivingEntity> near(ServerPlayer p,Vec3 pos,double radius){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(radius),
            v->v instanceof Enemy&&v.isAlive()&&!p.isAlliedTo(v)&&p.hasLineOfSight(v)&&v.getBoundingBox().distanceToSqr(pos)<=radius*radius);
    }
    static void push(ServerPlayer p,Vec3 velocity){
        p.setDeltaMovement(velocity);p.hurtMarked=true;
        Skills.timer(p,"launch",6);Skills.timer(p,"landing",35);
    }
    static void dash(ServerPlayer p,int i,int t){
        int k=t;
        if(k==1&&i==6)Cues.at(p,Cues.BLOOM.get(p.getRandom().nextInt(4)),.54f);
        Vec3 mid=p.position().add(0,1,0);
        if(k==2)ring(p,mid,0xffffff,.55,14);
        if(k==3){
            Vec3 d=p.getLookAngle();
            push(p,d.scale(i==7?1.18:2.55).add(0,.13,0));
            charge(p,i==7?8:20);
        }
        if(k>=3&&k<=7){
            if(i==6){
                Vec3 tail=p.getDeltaMovement().scale(-1);
                for(int a=0;a<6;a++)dust(p,mid.add(tail.scale(a/6.0)),a%2==0?0xfafaff:0x36baff,1.25f);
            }
            ring(p,mid,colors[i],.39,6);
            if(i==6)for(var v:near(p,mid,1.55)){
                if(v.hurt(p.damageSources().playerAttack(p),13))charge(p,12);
            }
        }
    }
    static void clearSeeds(ServerPlayer p){p.getPersistentData().remove("twoworlds.flowerBed");}
    static void seeds(ServerPlayer p,boolean fire){
        var bed=p.getPersistentData().getCompound("twoworlds.flowerBed");
        if(bed.getLong("end")<=now(p)||!bed.getString("dim").equals(p.level().dimension().location().toString())){
            clearSeeds(p);return;
        }
        for(int k=0;k<bed.getInt("size");k++){
            Vec3 q=new Vec3(bed.getDouble("x"+k),bed.getDouble("y"+k),bed.getDouble("z"+k));
            if(p.position().distanceTo(q)>32)continue;
            if(!fire){ring(p,q,colors[0],.4,8);continue;}
            for(int j=0;j<8;j++){
                Vec3 d=Vec3.directionFromRotation(0,j*45);
                for(int s=1;s<=5;s++)dust(p,q.add(d.scale(.54*s)),colors[1],1.1f);
            }
            for(var v:near(p,q,3))waterHit(p,v,9);
        }
        if(fire)clearSeeds(p);
    }
    static void spell(ServerPlayer p,int i){
        Vec3 eye=p.getEyePosition(),d=p.getLookAngle(),side=Vec3.directionFromRotation(0,p.getYRot()+90);
        Vec3 end=p.pick(18,1,false).getLocation();
        double length=eye.distanceTo(end);
        if(i==0){
            var bed=new net.minecraft.nbt.CompoundTag();
            bed.putLong("end",now(p)+120);bed.putString("dim",p.level().dimension().location().toString());
            for(int k=0;k<4&&k*3+1<length;k++){
                Vec3 q=eye.add(d.scale(1+k*3)).add(0,-.36,0);
                bed.putDouble("x"+k,q.x);bed.putDouble("y"+k,q.y);bed.putDouble("z"+k,q.z);bed.putInt("size",k+1);
                for(var v:near(p,q,2))v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,2));
            }
            p.getPersistentData().put("twoworlds.flowerBed",bed);push(p,d.scale(.9).add(0,.48,0));
        }else if(i==1||i==2){
            if(i==1)seeds(p,true);
            for(int j=i==1?0:-2;j<=(i==1?0:2);j++){
                Vec3 ray=d.add(side.scale(.145*j)).normalize();
                Vec3 stop=p.level().clip(new net.minecraft.world.level.ClipContext(eye,eye.add(ray.scale(18)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getLocation();
                for(double a=.6;a<eye.distanceTo(stop);a+=.42){
                    Vec3 q=eye.add(ray.scale(a));dust(p,q,colors[i],1);
                    var list=near(p,q,.47);
                    if(!list.isEmpty()){
                        var v=list.get(0);waterHit(p,v,i==1?11:8);
                        if(i==2)v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,70,2));
                        break;
                    }
                }
            }
        }else if(i==3){
            for(double s=1;s<Math.min(length,13);s+=.65){
                Vec3 q=eye.add(d.scale(s));
                for(int a:new int[]{-1,1})p.serverLevel().sendParticles(ParticleTypes.ENCHANT,
                    q.x+side.x*2*a,q.y,q.z+side.z*2*a,5,-side.x*a,.25,-side.z*a,.4);
                for(var v:near(p,q,2.2))if(v.hurt(p.damageSources().playerAttack(p),v.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)?16:9)){
                    v.addEffect(new MobEffectInstance(MobEffects.LEVITATION,16,1));
                }
            }
        }else if(i==4)push(p,d.scale(1.45).add(0,.2,0));
        else if(i==5){
            p.heal(7);p.getFoodData().eat(3,.4f);
            for(var v:near(p,p.position(),4)){v.igniteForSeconds(4);waterHit(p,v,6);}
        }
    }
    static void tick(ServerPlayer p){
        if(p.isSpectator())return;
        if(p.getPersistentData().contains("twoworlds.flowerBed")&&now(p)%5==0)seeds(p,false);
        int t=age(p,START),i=move(p);
        if(t>=lengths[i])return;
        if(i==6||i==7){dash(p,i,t);return;}
        Vec3 mid=p.position().add(0,1,0);
        if(i<6&&t==6)spell(p,i);
        if(i==4&&t>=6&&t<=15){
            ring(p,mid,colors[i],1.2+.7*Math.sin(t*.65),12);
            if(t==9||t==14)for(var v:near(p,mid,2.5))waterHit(p,v,8);
        }
        if(i==8||i==9||t<7){
            for(int k=0;k<6;k++){
                double a=k*Math.PI/3+t*.35,r=.55+.032*t;
                dust(p,mid.add(r*Math.cos(a),t*.08-.85,r*Math.sin(a)),i>=8?colors[k]:colors[i],1.2f);
            }
        }
        if(i==5&&t>=6&&t%2==0)ring(p,p.position().add(0,.2,0),colors[5],t*.18,18);
    }
}
