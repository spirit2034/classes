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
    CHECK(0,10), DEFEND(-16,120), SLASH(25,32), BUSTER(50,60), HEAL(32,60), THROW(0,50), DODGE(0,30), OK(65,60), REVIVE(90,200), FIRE(35,50), SONG(100,900), ULT(0,4800);
    final int cost, cooldown;
    Skills(int cost,int cooldown){this.cost=cost;this.cooldown=cooldown;}
    String key(){return "key.twoworlds."+name().toLowerCase(java.util.Locale.ROOT);}
    record Cast(int id,int targetId) implements CustomPacketPayload {
        Cast(int id){this(id,0);}
        static final Type<Cast> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("twoworlds","cast"));
        public Type<Cast> type(){return TYPE;}
    }
    static void register(IEventBus bus){
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("7").playToServer(Cast.TYPE,
            net.minecraft.network.codec.StreamCodec.composite(ByteBufCodecs.VAR_INT,Cast::id,ByteBufCodecs.VAR_INT,Cast::targetId,Cast::new),(m,c)->{
                if(m.id==101 && c.player() instanceof ServerPlayer flower){Bloom.cast(flower,m.targetId);return;}
                if(m.id==100 && c.player() instanceof ServerPlayer user)Salon.cast(user,m.targetId);
                else if(m.id>=0 && m.id<values().length && c.player() instanceof ServerPlayer p) values()[m.id].cast(p,m.targetId);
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
    static Skills[] list(int i){
        return switch(i){
            case 0->new Skills[]{SLASH,THROW,CHECK,DEFEND,DODGE,ULT};
            case 1->new Skills[]{BUSTER,OK,CHECK,DEFEND,DODGE,ULT};
            default->new Skills[]{FIRE,HEAL,THROW,REVIVE,SONG,CHECK,DEFEND,DODGE,ULT};
        };
    }
    int price(net.minecraft.world.entity.player.Player p){

        if(!Party.ultimate(p))return cost;
        return switch(this){case FIRE->0;case REVIVE->45;case BUSTER->30;default->cost;};
    }
    static void protect(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!Forms.enabled(p)||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        if(Party.protectedState(p)){e.setCanceled(true);return;}
        if(active(p,"evade")||active(p,"perfect")){
            e.setCanceled(true);
            if(!active(p,"reward")){Forms.gain(p,active(p,"perfect")?18:8);timer(p,"reward",6);}
            return;
        }
        if(active(p,"guard")){
            e.setAmount(e.getAmount()*(.65f-.05f*Growth.Perk.GUARD.rank(p)));
            if(!active(p,"reward")){Forms.gain(p,9);timer(p,"reward",6);}
        }
        if(Party.ultimate(p))e.setAmount(e.getAmount()*.55f);
    }
    static void pending(ServerPlayer p){
        long stamp=(long)p.getAttributeValue(Party.TEST);
        if(stamp>0 && p.level().getGameTime()-stamp/32>=32)p.getAttribute(Party.TEST).setBaseValue(0);
    }
    static LivingEntity looked(net.minecraft.world.entity.player.Player p,double reach){
        var eye=p.getEyePosition();var end=p.pick(reach,1,false).getLocation();
        var h=ProjectileUtil.getEntityHitResult(p,eye,end,p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
            a->a instanceof LivingEntity && a.isAlive() && a.isPickable() && !a.isSpectator(),eye.distanceToSqr(end));
        return h==null?null:(LivingEntity)h.getEntity();
    }
    private void cast(ServerPlayer p,int arg){
        if(!p.isAlive()||p.isSpectator()||!Forms.enabled(p)||!java.util.Arrays.asList(list(Party.role(p))).contains(this))return;
        var n=Party.data(p);long now=p.level().getGameTime();
        if(this==THROW && Motion.of(p)==Motion.HOLD){
            Motion.begin(p,Motion.IDLE);
            if(arg<1 || arg>10)return;
            var ally=p.serverLevel().getEntity(n.getInt("passenger"));
            if(!(ally instanceof ServerPlayer other)||!other.isAlive() || other.distanceTo(p)>5 || other!=p&&!other.isShiftKeyDown())return;
            other.setDeltaMovement(Motion.launch(p.getLookAngle(),arg));other.hurtMarked=true;other.fallDistance=0;
            timer(other,"landing",140);timer(other,"launch",4);Cues.at(other,Cues.JUMP,.7f);
            Growth.start(p,name(),cooldown);timer(p,"busy",10);Motion.begin(p,Motion.THROW);return;
        }
        if(active(p,"busy")||active(p,name())||Party.locked(p))return;
        var tp=p.getAttribute(Forms.TP);
        int price=price(p);
        if(tp.getBaseValue()<price){Cues.personal(p,Cues.UNAVAILABLE,.34f);timer(p,"busy",5);return;}
        boolean crit=false,ult=Party.ultimate(p);
        long stamp=(long)p.getAttributeValue(Party.TEST);
        if(stamp!=0&&stamp%32!=ordinal()+1)return;
        if(this==SLASH||this==FIRE||this==BUSTER){
            if(stamp==0){
                p.getAttribute(Party.TEST).setBaseValue(now*32+ordinal()+1);Cues.personal(p,Cues.CHECK,.5f);return;
            }
            long t=now-stamp/32;
            if(t<3)return;
            p.getAttribute(Party.TEST).setBaseValue(0);
            if(t>=32)return;
            crit=Math.abs(t-16)<=3;
        }
        Motion motion=Motion.IDLE;
        switch(this){
            case ULT -> {
                if(!Party.swap(p,0,false))return;
                n.putBoolean("down0",false);
                motion=Motion.ULT;Cues.at(p,Cues.SHINE,.65f);
            }
            case CHECK -> {
                LivingEntity target=looked(p,18);if(target==null)return;
                var attack=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                p.displayClientMessage(target.getDisplayName().copy().append("   HP "+(int)Math.ceil(target.getHealth())+"/"+(int)Math.ceil(target.getMaxHealth())+"   ATK "+(attack==null?0:(int)attack.getValue())+"   DEF "+target.getArmorValue()),true);
                p.getAttribute(Forms.TARGET).setBaseValue(target.getId());motion=Motion.CHECK;Cues.personal(p,Cues.CHECK,.6f);
            }
            case DEFEND -> {
                timer(p,"perfect",6);timer(p,"guard",26);motion=Motion.DEFEND;Cues.at(p,Cues.GUARD,.58f);
            }
            case DODGE -> {
                if(!p.onGround()||p.isPassenger())return;
                Vec3 v=p.getDeltaMovement().multiply(1,0,1);
                if(v.lengthSqr()<.001)v=p.getLookAngle().multiply(-1,0,-1);
                p.setDeltaMovement(v.normalize().scale(.86).add(0,.13,0));p.hurtMarked=true;
                timer(p,"evade",6);motion=Motion.DODGE;
            }
            case THROW -> {
                if(!p.onGround()||p.isPassenger()||arg!=0||Party.down(p,1))return;
                var ally=looked(p,4) instanceof ServerPlayer a?a:p;
                if(ally!=p&&!ally.isShiftKeyDown()){p.displayClientMessage(Component.translatable("twoworlds.consent"),true);return;}
                n.putInt("passenger",ally.getId());p.getAttribute(Forms.TARGET).setBaseValue(ally.getId());
                Motion.begin(p,Motion.HOLD);Cues.at(p,Cues.GRAB,.45f);return;
            }
            case REVIVE,HEAL -> {
                if(arg<0||arg>3)return;
                var target=arg==3?looked(p,16):null;
                if(this==REVIVE){
                    boolean any=false;
                    for(int i=0;i<3;i++)if(Party.down(p,i)&&(ult||arg==i))any=true;
                    if(!any){Cues.personal(p,Cues.UNAVAILABLE,.4f);return;}
                }else if(!ult && target==null && (arg==3 || !Party.down(p,arg)&&Party.hp(p,arg)>=Party.limit(p,arg)-.01))return;
                n.putInt("recipient",arg);n.putInt("external",target==null?-1:target.getId());
                motion=Motion.HEAL;
            }
            case SLASH -> motion=Motion.SLASH;
            case BUSTER -> motion=Motion.BUSTER;
            case FIRE,OK -> motion=Motion.CUT;
            case SONG -> {
                p.getAttribute(Party.INFERNO).setBaseValue(ult?1:0);
                motion=Motion.BEAM;
            }
        }
        n.putInt("cast",ordinal());n.putBoolean("critical",crit);
        n.putBoolean("launch",this==OK||this==FIRE);
        n.putFloat("yaw",p.getYRot());n.putFloat("pitch",p.getXRot());
        tp.setBaseValue(Math.clamp(tp.getBaseValue()-price,0,100));
        int cd=switch(this){
            case FIRE -> ult?6:cooldown-4*Growth.Perk.FOCUS.rank(p);
            case SONG -> (ult?1800:cooldown)-60*Growth.Perk.STEP.rank(p);
            case SLASH,BUSTER -> cooldown-3*Growth.Perk.PRAYER.rank(p);
            case DODGE -> Party.role(p)==0?cooldown-3*Growth.Perk.STEP.rank(p):cooldown;
            default -> cooldown;
        };
        Growth.start(p,name(),cd);
        Motion.begin(p,motion);
        timer(p,"busy",motion==Motion.BEAM?Buster.duration(p):this==FIRE&&ult?6:motion.length);
    }
    static void resolve(ServerPlayer p,Motion m,int t){
        var n=Party.data(p);Skills s=values()[n.getInt("cast")];
        boolean ult=Party.ultimate(p),crit=n.getBoolean("critical");
        float volume=crit?1f:.65f;
        if(m==Motion.SLASH){
            int[] frames=ult?new int[]{3,6,9,12,15,18}:new int[]{4,15};
            for(int i=0;i<frames.length;i++)if(t==frames[i]){
                Cues.at(p,Cues.SLASH,volume);Buster.fire(p,SLASH,crit,i);
            }
        }
        if(m==Motion.BUSTER){
            if(t==17)Cues.at(p,Cues.SWING,volume);
            if(t==20)Buster.fire(p,BUSTER,crit,0);
        }
        if(m==Motion.CUT && t==2 && (s==OK||s==FIRE) && n.getBoolean("launch")){
            n.putBoolean("launch",false);
            Cues.at(p,s==OK?Cues.SPELLCAST:Cues.FIRE,volume);Buster.fire(p,s,crit,0);
        }
        if(m==Motion.HEAL){
            if(t==5)Cues.at(p,s==REVIVE?Cues.REVIVE:Cues.SPELLCAST,.7f);
            if(t!=17)return;
            int id=n.getInt("recipient");float amount=healing(p);
            if(s==HEAL && id==3 && p.level().getEntity(n.getInt("external")) instanceof LivingEntity ally&&ally.isAlive()&&p.distanceTo(ally)<20)ally.heal(amount/4.5f);
            for(int i=0;i<3;i++)if(i==id||ult){
                if(s==REVIVE){if(Party.down(p,i))Party.heal(p,i,Party.limit(p,i)*.7f-Party.hp(p,i));}
                else Party.heal(p,i,amount);
            }
            p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),15,.55,.6,.55,0);
        }
        if(m==Motion.BEAM){
            if(t>=Buster.duration(p)-1){Motion.begin(p,Motion.IDLE);return;}
            if(t==1)Cues.at(p,Cues.POWER,.55f);
            int pulse=t-Buster.charge(p);
            if(pulse>=0&&pulse<Buster.duration(p)-Buster.charge(p)-8){
                if(pulse%20==0)Cues.at(p,Cues.BEAM,pulse==0?.8f:.44f);
                if(pulse%10==0)Buster.beam(p);
            }
        }
    }
    static float healing(ServerPlayer p){return (30+5*(float)p.getAttributeValue(Growth.Perk.PRAYER.ranks.get(2)))*(Party.ultimate(p)&&Party.role(p)==2?2:1);}
}
