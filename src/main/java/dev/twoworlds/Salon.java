package dev.twoworlds;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static dev.twoworlds.Growth.stat;

public final class Salon {
    private static final long MAX=1L<<52;
    static final Holder<Attribute> RCD=stat("salon_cd",MAX), UCD=stat("show_cd",MAX);
    static final Holder<Attribute> MODE=stat("tide",2), ENERGY=stat("energy",60), FANS=stat("fanfare",800),
        SHOW=stat("show",MAX), CAST=stat("salon",MAX), CHANGE=stat("change",MAX),
        STARS=stat("salon_kills",1000000), LINK=stat("link",1), MARK=stat("mark",Integer.MAX_VALUE),
        BLADE=stat("blade",MAX), HITS=stat("infused",6), STEP=stat("dance",MAX), ARK=stat("ark",MAX);
    static final Holder<Attribute> WAVE=stat("breaker",MAX);
    static final int[] LEVELS={0,10,25,45,70,100,140};
    static final int[] IMPACT={19,11,39};
    static final int[] PERIOD={58,24,96};
    static final float[] DRAIN={.024f,.016f,.036f};
    static final float[] DAMAGE={.16f,.075f,.32f};
    static long now(Player p){return p.level().getGameTime();}
    static double val(Player p,Holder<Attribute> a){return p.getAttributeValue(a);}
    static void set(Player p,Holder<Attribute> a,double v){p.getAttribute(a).setBaseValue(v);}
    static int age(Player p,Holder<Attribute> a){
        long start=(long)val(p,a);
        return start==0?Integer.MAX_VALUE:(int)Math.clamp(now(p)-start,0,Integer.MAX_VALUE);
    }
    static boolean on(Player p){return val(p,MODE)>0;}
    static boolean light(Player p){return val(p,MODE)==2;}
    public static boolean walking(Player p){return on(p)&&p.isAlive()&&!p.isSpectator()&&age(p,CAST)<600&&!p.isShiftKeyDown();}
    static boolean show(Player p){return on(p)&&age(p,SHOW)<360;}
    static int rank(Player p){
        int r=0;
        while(r<6&&val(p,STARS)>=LEVELS[r+1])r++;
        return r;
    }
    static int cap(Player p){return rank(p)>0?400:300;}
    static double fans(Player p){return show(p)?Math.min(cap(p),val(p,FANS)):0;}
    static void energy(ServerPlayer p,double n){set(p,ENERGY,Math.min(60,val(p,ENERGY)+n));}
    static void reset(ServerPlayer p){
        for(var a:List.of(SHOW,CAST,FANS,CHANGE,MARK,BLADE,HITS,STEP))set(p,a,0);
        adjust(p,0);
    }
    static void adjust(ServerPlayer p,double amount){
        float h=p.getHealth();
        Party.adjust(p,Attributes.MAX_HEALTH,"overture",amount);
        if(h>p.getMaxHealth())p.setHealth(p.getMaxHealth());
    }
    static void register(){
        NeoForge.EVENT_BUS.addListener(Salon::strike);
        NeoForge.EVENT_BUS.addListener(Salon::heal);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e)->{
            if(e.isWasDeath()&&e.getEntity() instanceof ServerPlayer p&&on(p))reset(p);
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e)->{
            if(e.getEntity() instanceof Enemy && e.getSource().getEntity() instanceof ServerPlayer p && on(p)){
                int before=rank(p);
                set(p,STARS,Math.min(1000000,val(p,STARS)+1));energy(p,5);
                if(rank(p)>before){
                    p.displayClientMessage(Component.literal("✦  C"+rank(p)+"  ✦").withColor(0xffd676),true);
                    Motion.sound(p,SoundEvents.PLAYER_LEVELUP,.6f,1.3f);
                }
            }
        });
    }
    // Party effects require mutual opt-in and an existing scoreboard team.
    static List<ServerPlayer> group(ServerPlayer p){
        var result=new ArrayList<ServerPlayer>();result.add(p);
        if(val(p,LINK)>0&&p.getTeam()!=null)
            p.serverLevel().players().stream().filter(q->p!=q&&q.isAlive()&&!q.isSpectator()&&p.isAlliedTo(q)
                &&val(q,LINK)>0&&p.distanceToSqr(q)<=24*24&&!Party.protectedState(q))
                .sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(3).forEach(result::add);
        return result;
    }
    static double bonus(ServerPlayer q,boolean healing){
        double best=0;
        for(var p:q.serverLevel().players())if(show(p)&&p.isAlive()&&group(p).contains(q))
            best=Math.max(best,fans(p)*(healing?.001:.0025)*(rank(p)>=3?1.24:1));
        return best;
    }
    static void heal(LivingHealEvent e){
        if(!(e.getEntity() instanceof ServerPlayer q))return;
        e.setAmount(e.getAmount()*(1+(float)bonus(q,true)));
        if(q.getHealth()+e.getAmount()>q.getMaxHealth()&&!Skills.active(q,"waterHeal")){
            for(var p:q.serverLevel().players())if(on(p)&&age(p,CAST)<600&&group(p).contains(q)
                &&!Skills.active(p,"overflow"))Skills.timer(p,"overflow",81);
        }
    }
    static void strike(LivingDamageEvent.Pre e){
        if(!(e.getSource().getEntity() instanceof ServerPlayer p)||p==e.getEntity()||e.getNewDamage()<=0)return;
        float hit=e.getNewDamage();
        if(on(p)&&e.getSource().getDirectEntity()==p&&!Forms.skillDamage(e.getSource())&&
            e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)){
            if(!(e.getEntity() instanceof Player))set(p,MARK,e.getEntity().getId());
            if(!Skills.active(p,"chord")){
                Skills.timer(p,"chord",5);energy(p,4);
                int count=now(p)-(long)val(p,STEP)/4<20?((int)val(p,STEP)&3)+1:0;
                set(p,STEP,now(p)*4+(count%4));
                if(age(p,ARK)>=120){set(p,ARK,now(p));hit+=p.getMaxHealth()*.16f;foam(p,e.getEntity(),12);}
                if(age(p,BLADE)<200&&val(p,HITS)>0){
                    set(p,HITS,val(p,HITS)-1);hit+=p.getMaxHealth()*(light(p)?.43f:.18f);
                    for(var q:group(p))if(light(p))drain(q,.01f);else restore(q,p.getMaxHealth()*.06f);
                    foam(p,e.getEntity(),14);
                }
            }
        }
        e.setNewDamage(hit*(1+(float)bonus(p,false)));
    }
    static void drain(ServerPlayer p,float f){
        if(p.isCreative()||p.getHealth()<=1)return;
        p.setHealth(Math.max(1,p.getHealth()-f*p.getMaxHealth()));
        // Sync the cost before vanilla's health packet so hurtTo sees no new hit.
        var hp=net.minecraft.network.syncher.SynchedEntityData.DataValue.create(
            dev.twoworlds.mixin.HealthAccess.health(),p.getHealth());
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(p.getId(),List.of(hp)));
    }
    static void restore(ServerPlayer p,float amount){
        Skills.timer(p,"waterHeal",1);p.heal(amount);
    }
    static void foam(ServerPlayer p,Entity v,int count){
        p.serverLevel().sendParticles(ParticleTypes.SPLASH,v.getX(),v.getY(.55),v.getZ(),count,.31,.29,.31,.11);
    }
    static boolean hostile(ServerPlayer p,LivingEntity v){
        return v.isAlive()&&!(v instanceof Player)&&!p.isAlliedTo(v)&&v.distanceToSqr(p)<=18*18
            &&p.hasLineOfSight(v)&&(v instanceof Enemy||v.getId()==(int)val(p,MARK));
    }
    static void waterHit(ServerPlayer p,LivingEntity target,float amount){
        var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("twoworlds","tide"));
        var holder=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(key);
        target.hurt(new net.minecraft.world.damagesource.DamageSource(holder,p,p),amount);
    }
    static void splash(ServerPlayer p,Vec3 pos,double radius,float amount){
        for(var v:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(radius),
                v->hostile(p,v)&&v.getBoundingBox().distanceToSqr(pos)<radius*radius)){
            waterHit(p,v,amount);foam(p,v,10);
        }
    }
    // Sweep a widening arc up to the first solid block or enemy.
    static void breaker(ServerPlayer p){
        Vec3 start=p.getEyePosition(),dir=p.getLookAngle();
        Vec3 side=Vec3.directionFromRotation(0,p.getYRot()+90),up=side.cross(dir);
        Vec3 end=p.pick(16,1,false).getLocation();
        double range=end.distanceTo(start);
        for(var v:p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(start,end).inflate(.75),v->hostile(p,v))){
            var hit=v.getBoundingBox().inflate(.65).clip(start,end);
            if(hit.isPresent())range=Math.min(range,start.distanceTo(hit.get()));
        }
        var level=p.serverLevel();
        for(double d=.8;d<range;d+=.45){
            double width=Math.min(1.5,.12*d+.28);
            for(int j=-2;j<=2;j++){
                double a=j*.57;
                Vec3 q=start.add(dir.scale(d-.32*a*a)).add(side.scale(width*Math.sin(a)))
                    .add(up.scale(.35*Math.cos(a+d*.45)));
                level.sendParticles(j==0?ParticleTypes.END_ROD:ParticleTypes.SPLASH,
                    q.x,q.y,q.z,1,.025,.025,.025,.008);
            }
        }
        Vec3 pos=start.add(dir.scale(range));
        for(int j=0;j<36;j++){
            double a=j*Math.PI/18;
            level.sendParticles(ParticleTypes.SPLASH,pos.x+1.8*Math.cos(a),pos.y,pos.z+1.8*Math.sin(a),3,.05,.14,.05,.09);
        }
        Motion.sound(p,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,.7f,1.18f);
        splash(p,pos,2.6,p.getMaxHealth()*.45f);
    }
    static void cast(ServerPlayer p,int skill){
        if(!on(p)||p.isSpectator()||!p.isAlive()||Skills.active(p,"curtain"))return;
        if(skill==2 && val(p,ENERGY)<60){
            p.displayClientMessage(Component.literal("✦  "+(int)val(p,ENERGY)+" / 60").withColor(0x72cfff),true);return;
        }
        long n=Math.max(1,now(p));
        if(skill==3&&age(p,WAVE)>=100){
            set(p,WAVE,n);
            Motion.sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.8f,1.25f);
        }else if(skill==0&&age(p,CHANGE)>=12){
            set(p,MODE,light(p)?1:2);set(p,CHANGE,n);set(p,Forms.TARGET,0);
            Motion.sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.85f,light(p)?1.55f:.84f);
            foam(p,p,22);
        }else if(skill==1&&age(p,CAST)>=400&&now(p)>=val(p,RCD)){
            set(p,RCD,n+400);
            set(p,CAST,n);set(p,Forms.TARGET,0);
            if(rank(p)>=6){set(p,BLADE,n);set(p,HITS,6);}
            if(!light(p))splash(p,p.position(),5,p.getMaxHealth()*.28f);
            Motion.sound(p,SoundEvents.PLAYER_SPLASH,.6f,1.15f);
        }else if(skill==2&&age(p,SHOW)>=300&&val(p,ENERGY)>=60&&now(p)>=val(p,UCD)){
            set(p,UCD,n+300);
            set(p,ENERGY,0);set(p,SHOW,n);set(p,FANS,rank(p)>0?150:0);
            splash(p,p.position(),9,p.getMaxHealth()*.46f);
            Motion.sound(p,SoundEvents.AMETHYST_BLOCK_RESONATE,.9f,.68f);
            Motion.sound(p,SoundEvents.PLAYER_LEVELUP,.48f,1.5f);
        }else return;
        Skills.timer(p,"curtain",skill==2?22:8);
    }
    static Vec3 anchor(Player p,int id,float pt){
        double t=now(p)%24000+pt;
        double yaw=Math.toRadians(p.getViewYRot(pt));
        double lateral=switch(id){case 0->-.94;case 1->1.43;case 2->-1.57;default->1.24;};
        double front=id==2?.51:id==0?-.39:.24;
        double y=(id==2?.76:id==1?1.49:id==0?2.07:1.27)+.105*Math.sin(t*Math.PI/30+id*2);
        return p.getPosition(pt).add(lateral*Math.cos(yaw)-front*Math.sin(yaw),y,lateral*Math.sin(yaw)+front*Math.cos(yaw));
    }
    static void tick(ServerPlayer p){
        if(!on(p)||p.isSpectator())return;
        if(age(p,WAVE)==9&&p.isAlive())breaker(p);
        if(walking(p)&&p.isInWater()&&!p.isPassenger()&&!p.isSwimming()&&!p.isUnderWater()){
            var top=p.blockPosition();
            if(p.level().getFluidState(top).is(net.minecraft.tags.FluidTags.WATER)
                && p.level().getFluidState(top.above()).isEmpty() && p.level().noCollision(p,p.getBoundingBox().move(0,top.getY()+1-p.getY(),0))){
                p.setDeltaMovement(p.getDeltaMovement().x,.29,p.getDeltaMovement().z);
                p.hurtMarked=true;
            }
        }
        int rank=rank(p);
        if(!show(p)&&val(p,FANS)>0){set(p,FANS,0);adjust(p,0);}
        var n=p.getPersistentData();
        if(show(p)||age(p,CAST)<600||Skills.active(p,"overflow")){
            var members=group(p);
            for(var q:members){
                String k="twow."+q.getUUID();
                if(show(p)&&age(p,SHOW)>0&&n.getLong(k+"tick")==now(p)-1&&n.getInt(k+"role")==Party.role(q)){
                    double delta=100*Math.abs(q.getHealth()-n.getFloat(k))/q.getMaxHealth();
                    if(delta>0)set(p,FANS,Math.min(rank>=2?800:cap(p),val(p,FANS)+delta*(rank>=2?3.5:1)*(members.size()==1?2:1)));
                }
                n.putFloat(k,q.getHealth());n.putLong(k+"tick",now(p));n.putInt(k+"role",Party.role(q));
                if(Skills.active(p,"overflow")&&now(p)%40==0)restore(q,q.getMaxHealth()*.02f);
            }
            if(rank>=2)adjust(p,Math.max(0,val(p,FANS)-400)*.0035*p.getAttributeBaseValue(Attributes.MAX_HEALTH));
            if(age(p,CAST)>=600)return;
            int t=age(p,CAST);
            if(light(p)){
                if(t%40==16){
                    for(var q:members){restore(q,p.getMaxHealth()*(rank>=5?.13f:.105f)+1);foam(p,q,7);}
                    Motion.sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.4f,1.55f);
                    if(rank>=4&&!Skills.active(p,"encore")){energy(p,4);Skills.timer(p,"encore",100);}
                }
                return;
            }
            if(t%4==0){
                var marked=p.level().getEntity((int)val(p,MARK));
                LivingEntity target=marked instanceof LivingEntity v&&hostile(p,v)?v:
                    p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(18),v->hostile(p,v)).stream()
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                set(p,Forms.TARGET,target==null?0:target.getId());
            }
            if(!(p.level().getEntity((int)val(p,Forms.TARGET)) instanceof LivingEntity target))return;
            for(int i=0;i<3;i++){
                if(t%PERIOD[i]!=IMPACT[i]||!hostile(p,target))continue;
                int count=0;
                for(var q:members)if(q.getHealth()>q.getMaxHealth()*.5f&&!q.isCreative()){
                    drain(q,DRAIN[i]);count++;
                }
                float power=p.getMaxHealth()*DAMAGE[i]*(1+count*.1f)*(rank>=5?1.22f:1)*(1+Math.min(.28f,p.getMaxHealth()*.007f));
                if(i==2)splash(p,target.position(),3,power);
                else waterHit(p,target,power);
                foam(p,target,i==2?21:6);
                energy(p,2);
                if(rank>=4&&!Skills.active(p,"encore")){energy(p,4);Skills.timer(p,"encore",100);}
                Motion.sound(p,i==2?SoundEvents.PLAYER_SPLASH:SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,.35f,i==2?.72f:1.4f);
            }
        }
    }
}
