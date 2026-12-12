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

    private static final KeyMapping HELP=new KeyMapping("key.twoworlds.help",GLFW.GLFW_KEY_K,"key.categories.twoworlds");
    private static final KeyMapping[] KEYS=new KeyMapping[Skills.values().length];
    private static float shownTP;
    public TwoWorlds(IEventBus bus) {
        Stage.register();
        bus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(SHIFT); e.register(HELP);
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
            previous = p; aiming=false;
            elapsed = 20;
            dark = false;
            ready = p != null;
        }
        if (p == null || mc.isPaused()) return;
        dark = Forms.dark(p);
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
        g.drawString(mc.font,"KRIS",x+2,y-8,cyan,false);
        String hpText=hp+"/"+max;
        g.drawString(mc.font,hpText,x+79-mc.font.width(hpText),y-8,-1,false);
        g.fill(x+2,y+1,x+79,y+5,0xff861125);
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
        if(HELP.isDown()){
            int row=g.guiHeight()/2-51;
            int mid=g.guiWidth()/2;
            g.fill(mid-85,row-4,mid+85,row+84,0xef000000);
            for(var skill:Skills.values()){
                var binding=KEYS[skill.ordinal()];
                String label=binding.getTranslatedKeyMessage().getString()+"  "+
                    net.minecraft.network.chat.Component.translatable(skill.key()).getString();
                String price=skill.cost==0?"":(skill.cost<0?"+":"")+Math.abs(skill.cost)+" TP";
                g.drawString(mc.font,mc.font.plainSubstrByWidth(label,116),mid-80,row,-1,false);
                g.drawString(mc.font,price,mid+80-mc.font.width(price),row,tp<skill.cost?0xffff9077:cyan,false);
                row+=12;
            }
        }
    }
}
