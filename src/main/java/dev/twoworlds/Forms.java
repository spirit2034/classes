package dev.twoworlds;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;

@Mod("twoworlds")
public class Forms {
    private static final ResourceLocation DARK = ResourceLocation.fromNamespaceAndPath("twoworlds","dark");
    private static final DeferredRegister<Attribute> REG = DeferredRegister.create(Registries.ATTRIBUTE,"twoworlds");
    static final DeferredHolder<Attribute,Attribute> TP = REG.register("tp", () ->
        new RangedAttribute("attribute.twoworlds.tp",0,0,100).setSyncable(true));
    static final DeferredHolder<Attribute,Attribute> CLIP=REG.register("clip",()->
        new RangedAttribute("attribute.twoworlds.clip",0,0,1L<<52).setSyncable(true));
    static final DeferredHolder<Attribute,Attribute> TARGET=REG.register("target",()->
        new RangedAttribute("attribute.twoworlds.target",0,0,Integer.MAX_VALUE).setSyncable(true));
    static final DeferredHolder<Attribute,Attribute> ENABLED=REG.register("kris",()->
        new RangedAttribute("attribute.twoworlds.kris",1,0,1).setSyncable(true));
    static boolean enabled(Player p){return p.getAttributeValue(ENABLED)>.5;}
    private static final String TIMER = "twoworlds_transition";

    public record Shift() implements CustomPacketPayload {
        static final Type<Shift> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("twoworlds","shift"));
        public Type<Shift> type() { return TYPE; }
    }

    public Forms(IEventBus bus) {
        Growth.register(bus);
        Buster.register(bus);
        REG.register(bus);
        Skills.register(bus);
        Cues.register(bus);
        bus.addListener((EntityAttributeModificationEvent e)->{
            e.add(EntityType.PLAYER,TARGET);
            e.add(EntityType.PLAYER,ENABLED);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent event)->{
            var root=net.minecraft.commands.Commands.literal("twoworlds");
            for(String mode:new String[]{"kris","off"}){
                root.then(net.minecraft.commands.Commands.literal(mode).executes(c->{
                    var user=c.getSource().getPlayerOrException();
                    if(Skills.active(user,"busy") || user.getPersistentData().getInt(TIMER)>0)return 0;
                    if(dark(user) && mode.equals("off"))switchForm(user);
                    user.getAttribute(ENABLED).setBaseValue(mode.equals("off")?0:1);
                    if(enabled(user) && !dark(user))
                        user.displayClientMessage(net.minecraft.network.chat.Component.translatable("twoworlds.light_hint",
                            net.minecraft.network.chat.Component.keybind("key.twoworlds.shift")),true);
                    else user.displayClientMessage(net.minecraft.network.chat.Component.literal("Two Worlds • "+mode),true);
                    return 1;
                }));
            }
            event.getDispatcher().register(root);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e)->{
            e.getEntity().getAttribute(ENABLED).setBaseValue(e.getOriginal().getAttributeValue(ENABLED));
            String key="twoworlds.soulCooldown";
            e.getEntity().getPersistentData().putLong(key,e.getOriginal().getPersistentData().getLong(key));
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingHealEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p && Motion.of(p)==Motion.SOUL)e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.AttackEntityEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p){
                if(Motion.of(p)==Motion.SOUL){e.setCanceled(true);return;}
                if(dark(p) && Motion.of(p)==Motion.IDLE && p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS))
                    Motion.begin(p,Motion.CUT);
            }
        });
        NeoForge.EVENT_BUS.addListener(Motion::death);
        bus.addListener((EntityAttributeModificationEvent e)->e.add(EntityType.PLAYER,CLIP));
        bus.addListener((EntityAttributeModificationEvent e) -> e.add(EntityType.PLAYER,TP));
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("4").playToServer(
            Shift.TYPE, StreamCodec.unit(new Shift()), (msg,ctx) -> {
                var p = ctx.player();
                if (p instanceof ServerPlayer sp && enabled(p) && p.isAlive() && !p.isSpectator() && !Skills.active(sp,"busy") && p.getPersistentData().getInt(TIMER)==0){
                    Growth.start(sp,"shift",20);
                    Motion.begin(sp,Motion.SHIFT);
                    p.getPersistentData().putInt(TIMER,20); }
            }));
        NeoForge.EVENT_BUS.addListener(Forms::tick);
        NeoForge.EVENT_BUS.addListener(Forms::damage);
        NeoForge.EVENT_BUS.addListener(Forms::combo);
        NeoForge.EVENT_BUS.addListener(Forms::block);
    }
    static boolean dark(Player p) {
        return p.getAttribute(Attributes.MAX_HEALTH).hasModifier(DARK);
    }
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        Motion.tick(p);
        var data = p.getPersistentData();
        int remaining = data.getInt(TIMER);
        if (remaining>0) {
            data.putInt(TIMER,--remaining);
            if (remaining==10 && !p.isSpectator()) {
                switchForm(p);
            }
        }
        if(dark(p) && !p.isSpectator() && p.tickCount%2==0 && !Skills.active(p,"graze")){
            // Reward a receding hostile projectile once, only outside the hitbox.
            for(var shot:p.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,
                    p.getBoundingBox().inflate(1.25))){
                if(!(shot.getOwner() instanceof Enemy) || shot.getDeltaMovement().lengthSqr()<.04 ||
                   shot.getBoundingBox().intersects(p.getBoundingBox()) || !p.hasLineOfSight(shot) ||
                   shot.position().subtract(p.getBoundingBox().getCenter()).dot(shot.getDeltaMovement())<=0)continue;
                String key="twoworlds.graze."+p.getUUID();
                if(shot.getPersistentData().getBoolean(key))continue;
                shot.getPersistentData().putBoolean(key,true);
                Cues.personal(p,Cues.GRAZE,.75f);gain(p,2+Growth.Perk.FOCUS.rank(p));Skills.timer(p,"graze",8);break;
            }
        }
        if (p.tickCount%20==0 && dark(p) && !p.isSpectator() &&
            !p.level().getEntities(p,p.getBoundingBox().inflate(5),
                a -> a instanceof Enemy && a.isAlive() && p.distanceToSqr(a)<=25 && p.hasLineOfSight(a)).isEmpty())
            gain(p,1);
    }
    static void switchForm(ServerPlayer p){
                var hp = p.getAttribute(Attributes.MAX_HEALTH);
                double fraction = (double)p.getHealth()/p.getMaxHealth();
                if (dark(p)) hp.removeModifier(DARK);
                else hp.addPermanentModifier(new AttributeModifier(DARK,70,AttributeModifier.Operation.ADD_VALUE));
                p.setHealth((float)(fraction*p.getMaxHealth()));
                p.getAttribute(TP).setBaseValue(0);
    }
    private static void gain(ServerPlayer p,int amount) {
        if (dark(p) && !p.isSpectator()) {
            var tp = p.getAttribute(TP);
            tp.setBaseValue(Math.min(100,tp.getBaseValue()+amount));
        }
    }
    private static void damage(LivingDamageEvent.Post e) {
        if(e.getEntity() instanceof ServerPlayer hurt && Forms.enabled(hurt) && e.getNewDamage()>0)
            Cues.at(hurt,Cues.HURT1,.47f);
        if (e.getSource().getEntity() instanceof ServerPlayer p && p!=e.getEntity() && e.getNewDamage()>0)
            gain(p,Math.min(10,(int)Math.ceil(e.getNewDamage())));
    }
    private static void combo(LivingDamageEvent.Pre e){
        if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !dark(p) ||
           Motion.of(p)!=Motion.CUT || Motion.age(p)>1 || e.getNewDamage()<=0 ||
           !p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS) || Skills.active(p,"cutLock"))return;
        // Count at most one target per swing, even on a sweeping attack.
        var data=p.getPersistentData();
        int count=Skills.active(p,"chain")?data.getInt("twoworlds.hits")+1:1;
        if(count==3){
            e.setNewDamage(e.getNewDamage()*1.25f);
            count=0;
            Cues.at(p,Cues.CRITICAL,.65f);
        }
        data.putInt("twoworlds.hits",count);
        Skills.timer(p,"chain",32);
        Skills.timer(p,"cutLock",9);
    }
    private static void block(LivingShieldBlockEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !dark(p) || !e.getBlocked() || e.getBlockedDamage()<=0)return;
        boolean timed=p.isBlocking() && p.getTicksUsingItem()<=10 && !Skills.active(p,"parry");
        if(timed){
            e.setShieldDamage(0);
            Skills.timer(p,"parry",20);
            Motion.sound(p,net.minecraft.sounds.SoundEvents.SHIELD_BLOCK,.6f,1.5f);
        }
        gain(p,timed?10:5);
        if(Motion.of(p)==Motion.IDLE)Motion.begin(p,Motion.PARRY);
    }
}
