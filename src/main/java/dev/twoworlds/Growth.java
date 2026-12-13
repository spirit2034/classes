package dev.twoworlds;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;

final class Growth {
    static final int MAX=21;
    private static final DeferredRegister<Attribute> REG=DeferredRegister.create(Registries.ATTRIBUTE,"twoworlds");
    private static final List<DeferredHolder<Attribute,Attribute>> DATA=new ArrayList<>();
    private static final Map<String,DeferredHolder<Attribute,Attribute>> CLOCKS=new HashMap<>();
    static final DeferredHolder<Attribute,Attribute> XP=stat("exp",Integer.MAX_VALUE);
    static DeferredHolder<Attribute,Attribute> stat(String name,long max){
        var h=REG.register(name,()->new RangedAttribute("attribute.twoworlds."+name,0,0,max).setSyncable(true));
        DATA.add(h);
        return h;
    }
    enum Perk {
        EDGE,GUARD,PRAYER,FOCUS,STEP;
        final DeferredHolder<Attribute,Attribute> value=stat("perk_"+name().toLowerCase(Locale.ROOT),4);
        final List<DeferredHolder<Attribute,Attribute>> ranks=List.of(value,stat("susie_"+ordinal(),4),stat("ralsei_"+ordinal(),4));
        int rank(Player p){return (int)p.getAttributeValue(ranks.get(Party.role(p)));}
    }
    static int xp(Player p){return (int)p.getAttributeValue(XP);}
    static int threshold(int lv){return (lv-1)*(lv+4)*5;}
    static int level(Player p){
        int n=1;
        while(n<MAX && xp(p)>=threshold(n+1))n++;
        return n;
    }
    static int available(Player p){
        int points=level(p)-1;
        for(var perk:Perk.values())points-=perk.rank(p);
        return Math.max(0,points);
    }
    static void start(ServerPlayer p,String key,int ticks){
        Skills.timer(p,key,ticks);
        p.getAttribute(CLOCKS.get(key)).setBaseValue(p.level().getGameTime()+ticks);
    }
    static int left(Player p,String key){
        return (int)Math.max(0,p.getAttributeValue(CLOCKS.get(key))-p.level().getGameTime());
    }
    record Choose(int id) implements CustomPacketPayload {
        static final Type<Choose> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("twoworlds","choose"));
        public Type<Choose> type(){return TYPE;}
    }
    static void register(IEventBus bus){
        Perk.values();
        for(var s:Skills.values()) CLOCKS.put(s.name(),stat("cd_"+s.name().toLowerCase(Locale.ROOT),1L<<52));
        CLOCKS.put("soulCooldown",stat("cd_soul",1L<<52));
        CLOCKS.put("shift",stat("cd_shift",1L<<52));
        REG.register(bus);
        bus.addListener((EntityAttributeModificationEvent e)->DATA.forEach(h->e.add(EntityType.PLAYER,h)));
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("7").playToServer(Choose.TYPE,
            ByteBufCodecs.VAR_INT.map(Choose::new,Choose::id),(m,ctx)->{
                if(!(ctx.player() instanceof ServerPlayer p) || !Forms.enabled(p) || !p.isAlive() || p.isSpectator()
                    || m.id<0 || m.id>=Perk.values().length || available(p)<1)return;
                var perk=Perk.values()[m.id];
                if(perk.rank(p)<4)p.getAttribute(perk.ranks.get(Party.role(p))).setBaseValue(perk.rank(p)+1);
            }));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e)->{
            for(var h:DATA)e.getEntity().getAttribute(h).setBaseValue(e.getOriginal().getAttribute(h).getBaseValue());
            CLOCKS.forEach((k,h)->e.getEntity().getPersistentData().putLong("twoworlds."+k,(long)e.getOriginal().getAttributeValue(h)));
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,Growth::kill);
        NeoForge.EVENT_BUS.addListener((LivingDamageEvent.Pre e)->{
            if(e.getSource().getEntity() instanceof ServerPlayer p && Forms.enabled(p) && p!=e.getEntity()){
                float bonus=.02f*(level(p)-1);
                if(Party.ultimate(p) && e.getSource().getDirectEntity()==p && !Forms.skillDamage(e.getSource()))bonus+=.6f;
                if(Forms.dark(p) && (Party.role(p)==0?p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS):Party.role(p)==1?e.getSource().getDirectEntity() instanceof Buster:e.getEntity().isOnFire()))
                    bonus+=.05f*Perk.EDGE.rank(p);
                e.setNewDamage(e.getNewDamage()*(1+bonus));
            }
        });
    }
    static void kill(LivingDeathEvent e){
        if(!(e.getEntity() instanceof Enemy) || !(e.getSource().getEntity() instanceof ServerPlayer p)
            || !Forms.enabled(p) || p.isSpectator())return;
        int before=level(p);
        p.getAttribute(XP).setBaseValue(Math.min(Integer.MAX_VALUE,(long)xp(p)+10));
        String line=level(p)>before?"* "+Party.NAME[Party.role(p)]+"   LV "+level(p)+"   +1 ◆":"* +10 EXP   "+xp(p)+" / "+threshold(before+1);
        if(before==MAX)line="* +10 EXP   LV MAX";
        p.displayClientMessage(Component.literal(line).withColor(level(p)>before?0xffff52:0xffffff),true);
    }
}
