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
import net.minecraft.world.level.ClipContext;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.*;
import org.joml.Vector3f;
import static dev.twoworlds.Salon.*;

final class Bloom {
    static Holder<Attribute> field(String key){return Growth.stat("flower_"+key,1L<<52);}
    static final Holder<Attribute> ENABLE=field("class"),PAIR=field("pair"),START=field("start"),
        MOVE=field("move"),OMEGA=field("omega"),METER=field("pollen"),GUN=field("sight"),
        RUN=field("run"),FLY=field("fly"),SPAN=field("span"),JUMPS=field("jumps"),DASH=field("dash");
    static final List<Holder<Attribute>> clocks=java.util.stream.IntStream.range(0,12).mapToObj(i->field("cd"+i)).toList();
    static final int[] colors={0x589bff,0xffd449,0x50f9ef,0xcd74ff,0xff722d,0x82ee60,0x397dff,0xffb344,0xfff6a3,0xffffff};
    static final int[] costs={5,12,5,300,55,200,30,20,3600,10,160,360};
    static final int[] lengths={10,12,5,20,14,20,16,10,52,10,16,16};
    static final int LIFE=800,INTRO=52;
    static final String LAST="twoworlds.dash_origin";
    static boolean on(Player p){return val(p,ENABLE)>0;}
    static boolean omega(Player p){return age(p,OMEGA)<LIFE;}
    static boolean active(Player p){return omega(p)&&age(p,OMEGA)>=INTRO;}
    static int move(Player p){return (int)val(p,MOVE);}
    static int left(Player p,int i){return (int)Math.max(0,val(p,clocks.get(i))-now(p));}
    static void init(){
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&on(p))reset(p);
        });
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Pre e)->{
            var v=e.getEntity();
            if(v instanceof Enemy&&v.level().getEntitiesOfClass(Petal.class,v.getBoundingBox().inflate(6,4,6),
                a->a.kind()==3&&a.inside(v)).size()>0)e.setNewDamage(e.getNewDamage()*1.4f);
        });
        NeoForge.EVENT_BUS.addListener((LivingFallEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p&&on(p)&&safe(p))e.setDamageMultiplier(0);
        });
    }
    static int span(Player p){return val(p,SPAN)==400?400:200;}
    static void boost(ServerPlayer p,boolean enabled){
        Party.adjust(p,net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,"omega_sprint",enabled?.105:0);
        Party.adjust(p,net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH,"omega_jump",enabled?.24:0);
    }
    static boolean safe(Player p){return age(p,DASH)<22||age(p,OMEGA)<85||age(p,RUN)<71||age(p,FLY)<span(p)+1;}
    static void flight(ServerPlayer p,boolean yes){
        Party.adjust(p,NeoForgeMod.CREATIVE_FLIGHT,"flower_wings",yes?1:0);
        if(yes&&!p.getAbilities().flying){p.getAbilities().flying=true;p.onUpdateAbilities();}
        if(!yes&&!p.mayFly()&&p.getAbilities().flying){p.getAbilities().flying=false;p.onUpdateAbilities();}
    }
    static void reset(ServerPlayer p){
        for(var a:List.of(START,OMEGA,GUN,PAIR,RUN,FLY,JUMPS,DASH))set(p,a,0);
        boost(p,false);flight(p,false);p.getPersistentData().remove(LAST);
    }
    static void choose(ServerPlayer p,boolean yes){
        if(on(p)==yes)return;
        reset(p);set(p,ENABLE,yes?1:0);
        if(yes)Cues.personal(p,Cues.BLOOM.get(6),.7f);
    }
    static void charge(ServerPlayer p,int n){
        if(!omega(p))set(p,METER,Math.min(100,val(p,METER)+n));
    }
    static void push(ServerPlayer p,Vec3 velocity){
        p.setDeltaMovement(velocity);p.hurtMarked=true;p.fallDistance=0;
        Skills.timer(p,"launch",6);Skills.timer(p,"landing",50);
    }
    static void cast(ServerPlayer p,int key){
        if(!on(p)||p.isSpectator()||!p.isAlive()||p.isPassenger()||key<0||key>8||
            age(p,OMEGA)<INTRO||age(p,DASH)<13)return;
        int pair=(int)val(p,PAIR);
        int i=switch(key){case 0->6;case 1->7;case 2->8;case 3->9;case 6->10;case 7->11;case 8->0;default->pair*2+key-4;};
        if(left(p,i)>0||((i<6||i==9)&&!active(p))||(i==8&&(omega(p)||val(p,METER)<100)))return;
        if(i==0&&(key!=8||pair!=0||p.onGround()||p.getAbilities().flying||p.isInWater()||val(p,JUMPS)>=2))return;
        if((i==10&&age(p,FLY)<span(p))||(i==11&&age(p,RUN)<70))return;
        if(i==3&&!Petal.seal(p)){
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Сет  ·  Наведи на землю"),true);return;
        }
        long n=now(p);
        set(p,MOVE,i);set(p,START,n);set(p,clocks.get(i),n+costs[i]);
        switch(i){
            case 0->{
                set(p,JUMPS,val(p,JUMPS)+1);
                var d=p.getDeltaMovement();
                push(p,new Vec3(d.x,.56,d.z));Petal.spawn(p,7,p.position(),Vec3.ZERO);
            }
            case 1->{
                if(val(p,GUN)==0){set(p,GUN,n);set(p,clocks.get(i),n+6);}
                else fire(p);
            }
            case 2->{
                Vec3 hand=Petal.flank(p,2,p.position()).add(0,1.02+.1*Math.sin(p.tickCount*.13+2),0);
                Vec3 source=clip(p,p.getEyePosition(),hand);
                Vec3 target=aim(p,p.getEyePosition(),p.getLookAngle()).pos();
                Petal.spawn(p,2,source,target.subtract(source).normalize().scale(1.45));
            }
            case 4->{Petal.orange(p);Cues.at(p,p.getRandom().nextBoolean()?Cues.ORANGE:Cues.ORANGE_ALT,.82f);}
            case 5->Petal.spawn(p,5,p.position().add(0,3.2,0),Vec3.ZERO);
            case 6->{set(p,DASH,n);push(p,Vec3.ZERO);Cues.at(p,Cues.BLOOM.get(p.getRandom().nextInt(4)),.65f);}
            case 7->{push(p,p.getLookAngle().scale(1.15).add(0,.13,0));charge(p,8);}
            case 8->{set(p,OMEGA,n);set(p,PAIR,0);set(p,METER,0);set(p,RUN,0);push(p,Vec3.ZERO);}
            case 9->{set(p,PAIR,(pair+1)%3);set(p,GUN,0);}
            case 10->{set(p,RUN,n);push(p,new Vec3(0,.14,0));charge(p,15);p.level().playSound(null,p,Cues.SAN.get(),net.minecraft.sounds.SoundSource.PLAYERS,.85f,1f);}
            case 11->{set(p,SPAN,active(p)?400:200);set(p,clocks.get(i),n+span(p)+160);set(p,FLY,n);flight(p,true);push(p,new Vec3(0,.35,0));}
        }
        if(i!=4&&i!=6&&i!=10&&(i!=1||age(p,GUN)==0))Cues.at(p,Cues.BLOOM.get(new int[]{9,10,11,12,13,14,0,7,5,8,7,9}[i]),i==2?.22f:.6f);
    }
    static void dust(ServerPlayer p,Vec3 v,int rgb,float size){
        var c=new Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f);
        p.serverLevel().sendParticles(new DustParticleOptions(c,size),v.x,v.y,v.z,1,0,0,0,0);
    }
    static void ring(ServerPlayer p,Vec3 at,int c,double r,int n){
        for(int k=0;k<n;k++){
            double a=k*2*Math.PI/n;
            dust(p,at.add(r*Math.cos(a),.12*Math.sin(6*a),r*Math.sin(a)),c,.93f);
        }
    }
    static boolean foe(Player p,LivingEntity v){return v instanceof Enemy&&v.isAlive()&&!p.isAlliedTo(v);}
    static Vec3 clip(Player p,Vec3 a,Vec3 b){
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
    }
    record Hit(Vec3 pos,LivingEntity mob){}
    static Hit trace(Player p,Vec3 a,Vec3 end,double width){
        Vec3 b=clip(p,a,end);
        LivingEntity victim=null;
        for(var v:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(width),v->foe(p,v))){
            var box=v.getBoundingBox().inflate(width);
            Vec3 hit=box.contains(a)?a:box.clip(a,b).orElse(null);
            if(hit!=null&&a.distanceToSqr(hit)<=a.distanceToSqr(b)&&p.hasLineOfSight(v)){victim=v;b=hit;}
        }
        return new Hit(b,victim);
    }
    static Hit aim(Player p,Vec3 a,Vec3 d){return trace(p,a,a.add(d.scale(42)),.12);}
    static Vec3 muzzle(Player p,Vec3 pos){return pos.add(0,3.45,0).add(Vec3.directionFromRotation(0,p.getYRot()+90).scale(1.4));}
    static void fire(ServerPlayer p){
        Hit h=aim(p,p.getEyePosition(),p.getLookAngle());
        Vec3 a=muzzle(p,p.position()),d=h.pos.subtract(a);
        int count=(int)(d.length()*3);
        for(int k=0;k<count;k++)dust(p,a.add(d.scale(k/(double)count)),k%2==0?0xffce39:0xfffed4,1.15f);
        if(h.mob!=null)waterHit(p,h.mob,15);
        ring(p,h.pos,colors[1],.42,12);Cues.at(p,Cues.SHOT,.66f);
    }
    static void dash(ServerPlayer p,int t){
        Vec3 mid=p.position().add(0,.94,0);
        var tag=p.getPersistentData();
        if(t<6){
            push(p,Vec3.ZERO);
            ring(p,mid,0xffffff,.82-.1*t,10);return;
        }
        if(t==6){
            push(p,p.getLookAngle().scale(2.65).add(0,.08,0));charge(p,20);
            tag.putLong(LAST,now(p));
        }else if(tag.contains(LAST)){
            Vec3 prev=new Vec3(tag.getDouble(LAST+"x"),tag.getDouble(LAST+"y"),tag.getDouble(LAST+"z"));
            if(prev.distanceToSqr(mid)>36){tag.remove(LAST);return;}
            Hit h=trace(p,prev,mid,.78);
            for(int a=0;a<7;a++)dust(p,prev.lerp(mid,a/7.),a%2==0?0x408aff:0x9defff,1.4f);
            if(h.mob!=null){
                h.mob.hurt(p.damageSources().playerAttack(p),14);charge(p,12);
                Vec3 back=prev.subtract(mid).multiply(1,0,1).normalize();
                if(back.lengthSqr()<.01)back=Vec3.directionFromRotation(0,p.getYRot()).scale(-1);
                push(p,back.scale(1.2).add(0,.43,0));
                tag.remove(LAST);ring(p,h.pos,0xffffff,.82,16);return;
            }
        }
        tag.putDouble(LAST+"x",mid.x);tag.putDouble(LAST+"y",mid.y);tag.putDouble(LAST+"z",mid.z);
    }
    static void tick(ServerPlayer p){
        boost(p,active(p)&&!p.isSpectator());
        if(val(p,FLY)>0){
            if(age(p,FLY)>=span(p)||p.isSpectator()){flight(p,false);set(p,FLY,0);Skills.timer(p,"landing",65);Skills.timer(p,"launch",4);}
            else if(!p.mayFly())flight(p,true);
        }
        if(p.isSpectator())return;
        if(p.onGround()&&val(p,JUMPS)>0)set(p,JUMPS,0);
        if(safe(p))p.fallDistance=0;
        if(!omega(p)&&val(p,GUN)!=0)set(p,GUN,0);
        int t=age(p,OMEGA),dash=age(p,DASH);
        if(t<INTRO){
            push(p,new Vec3(0,t<32?.115:.054,0));
            if(t>=32)ring(p,p.position().add(0,(t-32)*.105,0),0xffffff,1.3-(t-32)*.058,13);
            if(t==43)p.serverLevel().sendParticles(ParticleTypes.FLASH,p.getX(),p.getY()+1,p.getZ(),1,0,0,0,0);
        }else if(dash<14)dash(p,dash);
        else if(age(p,RUN)<70&&now(p)%3==0)Petal.spawn(p,7,p.position().add(0,-.04,0),Vec3.ZERO);
    }
}
