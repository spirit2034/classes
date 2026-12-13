package dev.twoworlds;

import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.*;
import net.neoforged.neoforge.registries.DeferredHolder;

final class Party {
    static final String[] NAME={"KRIS","SUSIE","RALSEI"};
    static final int[] MAX={90,110,70},COLOR={0xff31efff,0xffff4ace,0xff60ff83};
    static final DeferredHolder<Attribute,Attribute> ROLE=Growth.stat("member",2),END=Growth.stat("destiny",1L<<52),
        STROKE=Growth.stat("stroke",1L<<52),INFERNO=Growth.stat("inferno",1),
        TEST=Growth.stat("timing",1L<<52);
    static final List<DeferredHolder<Attribute,Attribute>> HP=List.of(Growth.stat("hp_k",100000),Growth.stat("hp_s",100000),Growth.stat("hp_r",100000));
    static final List<DeferredHolder<Attribute,Attribute>> LIMIT=List.of(Growth.stat("max_k",100000),Growth.stat("max_s",100000),Growth.stat("max_r",100000));
    static float limit(Player p,int i){
        if(role(p)==i)return p.getMaxHealth()*4.5f;
        float saved=(float)p.getAttributeValue(LIMIT.get(i));
        return saved>0?saved:MAX[i];
    }
    static final int FALL=16;
    static int role(Player p){return (int)p.getAttributeValue(ROLE);}
    static boolean ultimate(Player p){return Forms.enabled(p)&&p.getAttributeValue(END)>p.level().getGameTime();}
    static boolean locked(Player p){return switch(Motion.of(p)){case SOUL,FALL,ULT,HOLD,BEAM->true;default->false;};}
    static CompoundTag data(ServerPlayer p){
        var n=p.getPersistentData();
        if(!n.contains("party2"))n.put("party2",new CompoundTag());
        return n.getCompound("party2");
    }
    static final Map<Mob,Long> stunned=new WeakHashMap<>();
    static void register(){
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e)->{
            if(e.getEntity() instanceof Mob mob && !mob.level().isClientSide && stunned.getOrDefault(mob,0L)>mob.level().getGameTime())e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e)->{
            if(e.getOriginal() instanceof ServerPlayer old)e.getEntity().getPersistentData().put("party2",data(old).copy());
        });
        NeoForge.EVENT_BUS.addListener((LivingChangeTargetEvent e)->{
            if(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && protectedState(p))e.setNewAboutToBeSetTarget(null);
        });
    }
    static boolean protectedState(Player p){
        var m=Motion.of(p);return m==Motion.SOUL || m==Motion.FALL || m==Motion.ULT;
    }
    static float hp(Player p,int i){return i==role(p)&&Motion.of(p)!=Motion.FALL?p.getHealth()*4.5f:(float)p.getAttributeValue(HP.get(i));}
    static void set(ServerPlayer p,int i,float h){
        p.getAttribute(HP.get(i)).setBaseValue(Math.max(0,h));
        if(i==role(p)&&h>0)p.setHealth(h/4.5f);
    }
    static void adjust(ServerPlayer p,net.minecraft.core.Holder<Attribute> key,String name,double amount){
        var attr=p.getAttribute(key);
        var id=ResourceLocation.fromNamespaceAndPath("twoworlds",name);
        var old=attr.getModifier(id);
        if(old!=null&&old.amount()==amount)return;
        if(old!=null)attr.removeModifier(id);
        if(amount!=0){
            var modifier=new AttributeModifier(id,amount,AttributeModifier.Operation.ADD_VALUE);
            if(key.equals(Attributes.MAX_HEALTH))attr.addPermanentModifier(modifier);
            else attr.addTransientModifier(modifier);
        }
    }
    static void stats(ServerPlayer p){
        adjust(p,Attributes.MAX_HEALTH,"party_hp",MAX[role(p)]/4.5-20);
        adjust(p,Attributes.ATTACK_SPEED,"fast",ultimate(p)?2:0);
        adjust(p,Attributes.JUMP_STRENGTH,"leap",ultimate(p)?.20:0);
    }
    static void request(ServerPlayer p){
        if(!Forms.enabled(p)||!p.isAlive()||p.isSpectator()||Skills.active(p,"busy")||locked(p)||p.getAttributeValue(TEST)>0)return;
        for(int j=1;j<=2;j++){
            int i=(role(p)+j)%3;
            if(hp(p,i)>0 && !down(p,i) && swap(p,i,false)){
                Growth.start(p,"shift",20);Skills.timer(p,"busy",20);Motion.begin(p,Motion.SHIFT);return;
            }
        }
    }
    static final DeferredHolder<Attribute,Attribute> MASK=Growth.stat("down",7);
    static boolean downClient(Player p,int i){return ((int)p.getAttributeValue(MASK)&(1<<i))!=0;}
    static boolean down(ServerPlayer p,int i){return data(p).getBoolean("down"+i);}
    static boolean swap(ServerPlayer p,int next,boolean fallen){
        int from=role(p);
        if(from==next)return true;
        if(!fallen && (p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty()))return false;
        p.closeContainer();p.stopUsingItem();
        var inv=p.getInventory();var n=data(p);
        var saved=inv.save(new ListTag());
        var incoming=n.getList("bag"+next,Tag.TAG_COMPOUND);
        for(var tag:incoming)if(net.minecraft.world.item.ItemStack.parse(p.registryAccess(),tag).isEmpty()){
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Two Worlds: missing item, swap cancelled"),true);
            return false;
        }
        if(!ExtraSlots.swap(p,n,from,next))return false;
        p.getAttribute(LIMIT.get(from)).setBaseValue(p.getMaxHealth()*4.5f);
        n.put("bag"+from,saved);n.putInt("slot"+from,inv.selected);
        if(!fallen)set(p,from,p.getHealth()*4.5f);
        float hp=(float)p.getAttributeValue(HP.get(next));
        inv.load(incoming);n.remove("bag"+next);
        inv.selected=Math.clamp(n.getInt("slot"+next),0,8);
        p.getAttribute(ROLE).setBaseValue(next);
        stats(p);p.setHealth(hp<=0?1:hp/4.5f);
        if(hp>p.getMaxHealth()*4.5f){n.putFloat("restoreHp",hp);n.putLong("restoreTime",p.level().getGameTime()+1);}
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(inv.selected));
        inv.setChanged();p.inventoryMenu.sendAllDataToRemote();
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),13,.36,.52,.36,.035);
        return true;
    }
    static void heal(ServerPlayer p,int i,float amount){
        data(p).putBoolean("down"+i,false);
        set(p,i,Math.min(limit(p,i),hp(p,i)+amount));
    }
    static void death(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!Forms.enabled(p)||p.isSpectator()||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        e.setCanceled(true);p.setHealth(1);p.clearFire();p.stopRiding();p.stopUsingItem();
        var n=data(p);int i=role(p);
        n.putBoolean("down"+i,true);n.putLong("regen"+i,p.level().getGameTime()+300);
        set(p,i,0);p.getAttribute(TEST).setBaseValue(0);
        Motion.begin(p,Motion.FALL);Skills.timer(p,"busy",FALL);
    }
    static void fallen(ServerPlayer p){
        var alive=new ArrayList<Integer>();
        for(int i=0;i<3;i++)if(!down(p,i))alive.add(i);
        int next=ultimate(p)&&down(p,0)||alive.contains(0)||alive.isEmpty()?0:alive.get(p.getRandom().nextInt(alive.size()));
        if(!swap(p,next,true)){heal(p,role(p),MAX[role(p)]*.5f);Motion.begin(p,Motion.IDLE);return;}
        if(alive.isEmpty() || ultimate(p)&&down(p,0)){
            data(p).putBoolean("rapid",ultimate(p));
            data(p).putBoolean("down0",false);
            Motion.begin(p,Motion.SOUL);Skills.timer(p,"busy",ultimate(p)?24:240);
        }else{Motion.begin(p,Motion.SHIFT);Skills.timer(p,"busy",12);}
    }
    static void basic(ServerPlayer p){
        if(!ultimate(p)||role(p)!=0||locked(p)||!p.isAlive()||p.isSpectator()||Skills.active(p,"stroke"))return;
        Skills.timer(p,"stroke",2);
        p.getAttribute(STROKE).setBaseValue(p.level().getGameTime());
        if(!Skills.active(p,"auto")){
            Skills.timer(p,"auto",60);Buster.fire(p,Skills.SLASH,false,0);
        }
    }
    static void tick(ServerPlayer p){
        var n=data(p);
        if(!n.getBoolean("init")){
            n.putBoolean("init",true);
            for(int i=1;i<3;i++)set(p,i,MAX[i]);
        }
        stats(p);
        long now=p.level().getGameTime();
        if(n.getLong("restoreTime")==now && !down(p,role(p)) && p.getHealth()>=MAX[role(p)]/4.5f)
            p.setHealth(n.getFloat("restoreHp")/4.5f);
        int mask=0;for(int i=0;i<3;i++)if(down(p,i))mask|=1<<i;p.getAttribute(MASK).setBaseValue(mask);
        for(int i=0;i<3;i++)if(down(p,i)&&now>=n.getLong("regen"+i)){
            float h=hp(p,i)+10+p.getRandom().nextInt(6);
            n.putLong("regen"+i,now+300);
            set(p,i,h);if(h>=limit(p,i)*.25)n.putBoolean("down"+i,false);
        }
        var m=Motion.of(p);int t=(int)Motion.age(p);
        if((m==Motion.FALL && t>=15) || (m==Motion.IDLE && down(p,role(p))))fallen(p);
        if(m==Motion.SOUL && n.getBoolean("rapid")&&t>=23){
            p.setHealth(p.getMaxHealth());Motion.begin(p,Motion.IDLE);
        }
        if(locked(p)){
            long key=(long)p.getAttributeValue(Forms.CLIP);
            if(n.getLong("anchor")!=key){
                n.putLong("anchor",key);n.putDouble("ax",p.getX());n.putDouble("az",p.getZ());
            }
            double x=n.getDouble("ax"),z=n.getDouble("az");
            if(Math.hypot(p.getX()-x,p.getZ()-z)>.09 && p.distanceToSqr(x,p.getY(),z)<9)
                p.connection.teleport(x,p.getY(),z,p.getYRot(),p.getXRot());
            p.setDeltaMovement(0,Math.min(0,p.getDeltaMovement().y),0);p.hurtMarked=true;}
        if(protectedState(p)){
            for(var mob:p.level().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(32))){
                if(mob.getTarget()==p)mob.setTarget(null);
                if(m==Motion.ULT && mob instanceof net.minecraft.world.entity.monster.Enemy && mob.distanceTo(p)<14){
                    mob.setTarget(null);mob.getNavigation().stop();
                    if(t>=6)stunned.put(mob,now+60-t);
                    if(t<3)mob.knockback(1.6,p.getX()-mob.getX(),p.getZ()-mob.getZ());
                    mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,5,9,false,false));
                }
            }
        }
        if(m==Motion.ULT&&t>=44&&!ultimate(p)){
            p.getAttribute(END).setBaseValue(now+3540);
            for(int i=0;i<3;i++)heal(p,i,100000);
        }
        Skills.pending(p);
    }
}
