package dev.twoworlds;

import net.minecraft.client.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value="twoworlds", dist=Dist.CLIENT)
public class TwoWorlds {
    private static final KeyMapping SHIFT = new KeyMapping("key.twoworlds.shift", GLFW.GLFW_KEY_B,"key.categories.twoworlds");
    private static final ResourceLocation LIGHT = texture("light"), DARK = texture("dark");
    private static int elapsed = 20;
    private static boolean dark, ready;
    private static Object previous;

    static final KeyMapping TREE=new KeyMapping("key.twoworlds.tree",GLFW.GLFW_KEY_J,"key.categories.twoworlds");
    private static final KeyMapping HELP=new KeyMapping("key.twoworlds.help",GLFW.GLFW_KEY_K,"key.categories.twoworlds");
    private static final KeyMapping[] KEYS=new KeyMapping[Skills.values().length];
    private static float shownTP, trailingHp;
    private static int cardTicks, cardColor;
    private static long lastClip;
    private static String card="";
    private static void combatText(net.minecraft.client.player.LocalPlayer p){
        if(cardTicks>0)cardTicks--;
        long stamp=(long)p.getAttributeValue(Forms.CLIP);
        if(stamp==lastClip)return;
        lastClip=stamp;
        Motion m=Motion.of(p);
        if(m==Motion.SOUL || m==Motion.SHIFT){cardTicks=0;return;}
        if(!Forms.dark(p))return;
        String key=switch(m){
            case DEFEND -> "guard";
            case HEAL -> "heal";
            case THROW -> "throw";
            case BUSTER -> "buster";
            case SLASH -> "slash";
            case CHECK -> "check";
            default -> null;
        };
        if(key==null)return;
        if(m==Motion.CHECK){
            if(!(p.level().getEntity((int)p.getAttributeValue(Forms.TARGET)) instanceof net.minecraft.world.entity.LivingEntity target))return;
            var atk=target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            String stats="  HP "+(int)Math.ceil(target.getHealth())+"/"+(int)target.getMaxHealth()+
                (atk==null?"":"  AT "+(int)atk.getValue())+"  DF "+target.getArmorValue();
            card=Minecraft.getInstance().font.plainSubstrByWidth(target.getDisplayName().getString(),75)+stats;
        }else card=net.minecraft.network.chat.Component.translatable("twoworlds.line."+key).getString();
        cardColor=switch(m){
            case BUSTER,THROW -> 0xffff74d4;
            case HEAL -> 0xff79ff9c;
            default -> 0xff55edff;
        };
        cardTicks=m==Motion.CHECK?65:m.length;
    }
    public TwoWorlds(IEventBus bus) {
        Stage.register();
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->e.registerEntityRenderer(Buster.TYPE.get(),BusterRenderer::new));
        bus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(SHIFT); e.register(HELP);e.register(TREE);
            int[] codes={GLFW.GLFW_KEY_C,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_H,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_LEFT_ALT};
            for(var skill:Skills.values()){
                int i=skill.ordinal();
                e.register(KEYS[i]=new KeyMapping(skill.key(),codes[i],"key.categories.twoworlds"));
            }
        });
        NeoForge.EVENT_BUS.addListener(TwoWorlds::tick);
        NeoForge.EVENT_BUS.addListener(TwoWorlds::hud);
    }
    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("twoworlds","textures/"+name+".png");
    }
    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (previous != p) {
            previous = p; aiming=false;cardTicks=0;lastClip=0;trailingHp=0;
            elapsed = 20;
            dark = false;
            ready = p != null;
        }
        if (p == null || mc.isPaused()) return;
        while(TREE.consumeClick())if(mc.screen==null && Forms.enabled(p) && !p.isSpectator() && p.isAlive())
            mc.setScreen(new SoulScreen());
        dark = Forms.dark(p);
        combatText(p);
        float ratio=p.getHealth()/p.getMaxHealth();
        trailingHp=Math.max(ratio,trailingHp-.025f);
        float value=(float)p.getAttributeValue(Forms.TP);
        shownTP=dark ? shownTP+(value-shownTP)*.42f : 0;
        if(Math.abs(shownTP-value)<.2f)shownTP=value;
        for(int i=0;i<KEYS.length;i++)while(KEYS[i].consumeClick()){
            if(i==Skills.THROW.ordinal() && dark && mc.screen==null && elapsed==20){
                aiming=true;cancelled=false;
                aimId=mc.crosshairPickEntity instanceof net.minecraft.world.entity.player.Player a && p.distanceTo(a)<=4?a.getId():p.getId();
                continue;
            }
            if(dark && mc.screen==null && elapsed==20)
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Skills.Cast(i));
        }
        if(aiming){
            if(!dark || mc.screen!=null || mc.options.keyUse.isDown() || !p.isAlive()) cancelled=true;
            if(!KEYS[Skills.THROW.ordinal()].isDown()){
                if(!cancelled)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Skills.Cast(Skills.THROW.ordinal(),aimId));
                aiming=false;
            }
        }
        if (elapsed < 20) ++elapsed;
        while (SHIFT.consumeClick()) {
            if (elapsed < 20 || mc.screen != null || !p.isAlive() || p.isSpectator()) continue;
            var resources = mc.getResourceManager();
            ready = resources.getResource(LIGHT).isPresent() && resources.getResource(DARK).isPresent();
            if (ready) {
                elapsed = 0;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Forms.Shift());
            }
            else p.displayClientMessage(net.minecraft.network.chat.Component.literal("Two Worlds: нужны light.png и dark.png"),true);
        }
    }
    public static ResourceLocation skin(net.minecraft.world.entity.player.Player p){
        return !Forms.enabled(p)?null:Forms.dark(p)?DARK:LIGHT;
    }
    static int aimId;
    static boolean aiming;
    static boolean cancelled;
    private static void hud(RenderGuiLayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if(mc.gameMode==null)return;
        // Creative omits the entire player health layer. Keep its hotbar intact.
        boolean creative=mc.gameMode.getPlayerMode()==net.minecraft.world.level.GameType.CREATIVE;
        var layer=creative?net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR:
            net.neoforged.neoforge.client.gui.VanillaGuiLayers.PLAYER_HEALTH;
        if(!event.getName().equals(layer))return;
        var p=mc.player;
        if(p==null || p.isSpectator() || mc.getCameraEntity()!=p || !Forms.dark(p))return;
        if(!creative)event.setCanceled(true);
        var g = event.getGuiGraphics();
        int x = g.guiWidth()/2-91, y = g.guiHeight()-mc.gui.leftHeight;
        int hp = (int)Math.ceil(p.getHealth()), max = (int)Math.ceil(p.getMaxHealth());
        int extra = (int)Math.ceil(p.getAbsorptionAmount());
        int cyan=0xff39efff;
        g.fill(x-1,y-10,x+82,y+7,0xee000000);
        g.fill(x,y-10,x+81,y-9,cyan);
        SoulScreen.heart(g,x+2,y-7);
        g.drawString(mc.font,"KRIS",x+13,y-8,cyan,false);
        String hpText=hp+"/"+max;
        g.drawString(mc.font,hpText,x+79-mc.font.width(hpText),y-8,-1,false);
        g.fill(x+2,y+1,x+79,y+5,0xff861125);
        g.fill(x+2,y+1,x+2+Math.round(77*trailingHp),y+5,0xffffd575);
        g.fill(x+2,y+1,x+2+Math.round(77*p.getHealth()/p.getMaxHealth()),y+5,cyan);
        if(extra>0) g.drawString(mc.font,"+"+extra,x-5-mc.font.width("+"+extra),y-7,0xffffdf58,false);
        mc.gui.leftHeight+=18;
        int tp=(int)p.getAttributeValue(Forms.TP);
        if(tp>0 || shownTP>0 || HELP.isDown()){
            int top=g.guiHeight()/2-30;
            int color=tp==100?0xffffea56:0xffff9636;
            for(int i=0;i<7;i++){
                int yy=top+6-i;
                g.fill(24+i,yy,25+i,yy+60,0xff610807);
                g.fill(24+i,yy+60-Math.round(.6f*shownTP),25+i,yy+60,color);
            }
            g.fill(2,top+19,24,top+42,0xbb000000);
            g.drawCenteredString(mc.font,"TP",13,top+21,-1);
            g.drawCenteredString(mc.font,tp==100?"MAX":tp+"%",13,top+32,color);
        }
        if(mc.screen!=null)return;
        var skills=Skills.values();
        int mid=g.guiWidth()/2;
        if(HELP.isDown()){
            int row=g.guiHeight()/2-72;
            g.fill(mid-127,row-6,mid+127,row+145,-1);
            g.fill(mid-125,row-4,mid+125,row+143,0xfa000000);
            g.drawString(mc.font,"KRIS   LV "+Growth.level(p),mid-116,row+3,cyan,false);
            String tree=TREE.getTranslatedKeyMessage().getString()+"  SP "+Growth.available(p);
            g.drawString(mc.font,tree,mid+116-mc.font.width(tree),row+3,SoulScreen.GOLD,false);
            row+=21;
            for(int i=0;i<skills.length+2;i++){
                boolean skill=i<skills.length,shift=i==skills.length;
                String name=skill?skills[i].name():shift?"shift":"soulCooldown";
                String label=skill?net.minecraft.network.chat.Component.translatable(skills[i].key()).getString():
                    net.minecraft.network.chat.Component.translatable(shift?"key.twoworlds.shift":"twoworlds.soul").getString();
                String key=skill?KEYS[i].getTranslatedKeyMessage().getString():shift?SHIFT.getTranslatedKeyMessage().getString():"*";
                int left=Growth.left(p,name);
                int cost=skill?skills[i].cost:0;
                String price=cost==0?"":(cost<0?"+":"")+Math.abs(cost)+" TP";
                g.drawString(mc.font,mc.font.plainSubstrByWidth(key,36),mid-116,row,SoulScreen.GOLD,false);
                g.drawString(mc.font,mc.font.plainSubstrByWidth(label,100),mid-77,row,-1,false);
                g.drawString(mc.font,price,mid+65-mc.font.width(price),row,tp<cost?0xffff9077:cyan,false);
                String cd=left==0?net.minecraft.network.chat.Component.translatable("twoworlds.ready").getString():clock(left);
                g.drawString(mc.font,cd,mid+116-mc.font.width(cd),row,left==0?0xff75f798:0xffffaf5f,false);
                row+=13;
            }
        }else{
            if(cardTicks>0 && g.guiHeight()>=195){
                int yy=g.guiHeight()-mc.gui.leftHeight-28;
                String text=mc.font.plainSubstrByWidth(card,Math.min(212,g.guiWidth()-110));
                int w=mc.font.width(text)+28,xx=mid-w/2;
                g.fill(xx,yy,xx+w,yy+18,-1);
                g.fill(xx+1,yy+1,xx+w-1,yy+17,0xff030309);
                g.drawString(mc.font,"*",xx+6,yy+6,cardColor,false);
                g.drawString(mc.font,text,xx+17,yy+5,-1,false);
            }
            int row=g.guiHeight()-36;
            for(var skill:skills){
                int left=Growth.left(p,skill.name());
                if(left==0)continue;
                String key=KEYS[skill.ordinal()].getTranslatedKeyMessage().getString();
                String line=mc.font.plainSubstrByWidth(key,30)+" "+clock(left);
                int right=g.guiWidth()-6;
                g.fill(right-56,row-2,right+2,row+10,0xd2000000);
                g.fill(right-56,row+8,right-56+56*Math.min(left,skill.cooldown)/skill.cooldown,row+9,cyan);
                g.drawString(mc.font,line,right-mc.font.width(line),row,-1,false);
                row-=14;
            }
        }
    }
    static String clock(int ticks){
        int n=(ticks+1)/2;
        return n>=600?(n/600)+":"+((n/10%60)<10?"0":"")+(n/10%60):n/10+"."+n%10;
    }
}
