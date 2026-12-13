package dev.twoworlds;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@Mod(value="twoworlds",dist=Dist.CLIENT)
public class TwoWorlds {
    static KeyMapping key(String name,int code){return new KeyMapping("key.twoworlds."+name,code,"key.categories.twoworlds");}
    static final KeyMapping TREE=key("tree",74),HELP=key("help",75),SHIFT=key("shift",66);
    static final KeyMapping[] KEYS={key("primary",82),key("throw",86),key("heal",72),key("revive",78),key("song",89),
        key("check",67),key("defend",88),key("dodge",GLFW.GLFW_KEY_LEFT_ALT),key("ult",85)};
    static int slot(Skills s){return switch(s){
        case SLASH,BUSTER,FIRE->0;case THROW->1;case HEAL,OK->2;case REVIVE->3;case SONG->4;case CHECK->5;case DEFEND->6;case DODGE->7;case ULT->8;
    };}
    static String binding(Skills s){return KEYS[slot(s)].getTranslatedKeyMessage().getString();}
    static Skills selection;
    static int target,selectedAt,power=5,aimId,role=-1;
    static boolean aiming,cancelled,direct;
    static Player previous;
    static final ResourceLocation[] TEX={tex("dark"),tex("susie"),tex("ralsei")};
    static ResourceLocation tex(String name){return ResourceLocation.fromNamespaceAndPath("twoworlds","textures/"+name+".png");}
    public static ResourceLocation skin(Player p){
        if(Bloom.on(p))return BloomView.skin(p);
        if(Salon.on(p))return TideView.SKIN;
        return Forms.enabled(p)?TEX[Party.role(p)]:null;
    }
    public static boolean slim(Player p){return !Bloom.on(p)&&(Salon.on(p)||Party.role(p)==2);}
    public TwoWorlds(IEventBus bus){
        Stage.register();
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickEmpty e)->{
            if(Party.ultimate(e.getEntity())&&Party.role(e.getEntity())==0)
                PacketDistributor.sendToServer(new Forms.AirSwing());
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->e.registerEntityRenderer(Buster.TYPE.get(),BusterRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->e.registerEntityRenderer(Petal.TYPE.get(),PetalRenderer::new));
        bus.addListener((RegisterKeyMappingsEvent e)->{
            e.register(TREE);e.register(HELP);e.register(SHIFT);
            for(var k:KEYS)e.register(k);
        });
        NeoForge.EVENT_BUS.addListener(TwoWorlds::tick);
        NeoForge.EVENT_BUS.addListener(TwoWorlds::hud);
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent e)->{
            if(!Party.locked(e.getEntity()))return;
            var input=e.getInput();input.forwardImpulse=input.leftImpulse=0;
            input.up=input.down=input.left=input.right=input.jumping=false;
        });
        NeoForge.EVENT_BUS.addListener((InputEvent.MouseScrollingEvent e)->{
            if(e.getScrollDeltaY()==0)return;
            int step=e.getScrollDeltaY()>0?1:-1;
            if(aiming)power=Math.clamp(power+step,1,10);
            else if(selection!=null){direct=false;target=Math.floorMod(target-step,3);}
            else return;
            e.setCanceled(true);
        });
    }
    static void send(Skills s,int value){PacketDistributor.sendToServer(new Skills.Cast(s.ordinal(),value));}
    static net.minecraft.client.resources.sounds.SimpleSoundInstance track;
    static long songEnd;
    static void music(Minecraft mc,Player player){
        long end=player!=null && Party.ultimate(player)?(long)player.getAttributeValue(Party.END):0;
        if(end!=songEnd){
            if(track!=null)mc.getSoundManager().stop(track);
            track=null;songEnd=end;
            if(end!=0){
                mc.getMusicManager().stopPlaying();
                track=net.minecraft.client.resources.sounds.SimpleSoundInstance.forMusic(Cues.MUSIC.get());
                mc.getSoundManager().play(track);
            }
        }
        if(track!=null && player.tickCount%20==0)mc.getMusicManager().stopPlaying();
    }
    static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();var p=mc.player;
        music(mc,p);
        if(p==null || p!=previous || role!=Party.role(p)){
            previous=p;role=p==null?-1:Party.role(p);selection=null;aiming=false;
        }
        if(p==null || mc.isPaused())return;
        if(Bloom.on(p)&&p.isAlive()&&!p.isSpectator()&&mc.screen==null){selection=null;aiming=false;BloomView.input();return;}
        if(Salon.on(p)&&p.isAlive()&&!p.isSpectator()&&mc.screen==null){
            selection=null;aiming=false;TideView.input(p);return;
        }
        if(!Forms.enabled(p)||p.isSpectator()||!p.isAlive()||mc.screen!=null){
            for(var k:KEYS)while(k.consumeClick()){}
            while(SHIFT.consumeClick()){}while(TREE.consumeClick()){}
            selection=null;aiming=false;return;
        }
        aiming=Motion.of(p)==Motion.HOLD;
        if(aiming){
            aimId=(int)p.getAttributeValue(Forms.TARGET);
            if(mc.options.keyJump.isDown()||mc.options.keyShift.isDown()){send(Skills.THROW,-1);aiming=false;}
        }
        if(Party.protectedState(p)||p.tickCount-selectedAt>120||mc.options.keyShift.isDown())selection=null;
        if(selection==Skills.HEAL&&direct&&p.tickCount-selectedAt>5){send(selection,3);selection=null;direct=false;}
        while(TREE.consumeClick())if(!Party.locked(p))mc.setScreen(new SoulScreen());
        while(SHIFT.consumeClick()){selection=null;PacketDistributor.sendToServer(new Forms.Shift());}
        for(var skill:Skills.list(role))while(KEYS[slot(skill)].consumeClick()){
            if(skill==Skills.THROW){send(skill,aiming?power:0);continue;}
            if(skill==Skills.HEAL||skill==Skills.REVIVE){
                if(selection==skill){
                    send(skill,skill==Skills.HEAL && p.tickCount-selectedAt<=5?2:target);selection=null;
                }else{
                    direct=skill==Skills.HEAL&&Skills.looked(p,16)!=null;
                    selection=skill;selectedAt=p.tickCount;target=role;
                    if(skill==Skills.REVIVE)for(int i=0;i<3;i++)if(Party.downClient(p,i)){target=i;break;}
                }
            }else{selection=null;send(skill,0);}
        }
        for(var k:KEYS)while(k.consumeClick()){}
    }
    static String clock(int ticks){int n=(ticks+1)/2;return n>=600?n/600+":"+((n/10%60)<10?"0":"")+(n/10%60):n/10+"."+n%10;}
    static void hud(RenderGuiLayerEvent.Pre e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p!=null&&Bloom.on(p)&&!p.isSpectator()){BloomView.hud(e,p);return;}
        if(p!=null&&Salon.on(p)&&!p.isSpectator()){TideView.hud(e,p);return;}
        if(p==null||mc.gameMode==null||mc.getCameraEntity()!=p||p.isSpectator()||!Forms.enabled(p))return;
        boolean creative=mc.gameMode.getPlayerMode()==net.minecraft.world.level.GameType.CREATIVE;
        if(!e.getName().equals(creative?net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR:net.neoforged.neoforge.client.gui.VanillaGuiLayers.PLAYER_HEALTH))return;
        if(!creative)e.setCanceled(true);
        var g=e.getGuiGraphics();var f=mc.font;
        int mid=g.guiWidth()/2,y=g.guiHeight()-mc.gui.leftHeight-22,w=Math.min(108,(g.guiWidth()-10)/3),r=Party.role(p);
        for(int i=0;i<3;i++){
            int x=mid-w*3/2+w*i,dy=y-(i==r?4:0),c=Party.COLOR[i];
            g.fill(x,dy,x+w-1,dy+21,i==r?c:0xff303039);g.fill(x+1,dy+1,x+w-2,dy+20,0xfa000000);
            if(i==r)SoulScreen.heart(g,x+4,dy+5);
            int h=(int)Math.ceil(Party.hp(p,i)-.0001),max=Math.round(Party.limit(p,i));
            h=Math.clamp(h,0,max);
            String status=h+"/"+max;
            g.drawString(f,Party.NAME[i],x+(i==r?14:4),dy+4,i==r?c:-1,false);
            g.drawString(f,status,x+w-5-f.width(status),dy+4,Party.downClient(p,i)?0xffff4959:-1,false);
            g.fill(x+4,dy+14,x+w-5,dy+18,0xff5c111d);
            g.fill(x+4,dy+14,x+4+(w-9)*h/Math.max(1,max),dy+18,c);
        }
        mc.gui.leftHeight+=36;
        if(mc.screen!=null)return;
        int tp=(int)p.getAttributeValue(Forms.TP),top=g.guiHeight()/2-42;
        int orange=tp>=100?0xffffff41:0xffff9538;
        for(int i=0;i<8;i++){
            int yy=top+7-i;
            g.fill(24+i,yy,25+i,yy+72,0xff690004);g.fill(24+i,yy+72-72*tp/100,25+i,yy+72,orange);
        }
        g.fill(2,top+24,24,top+55,0xe9000000);
        g.drawCenteredString(f,"TP",13,top+26,-1);g.drawCenteredString(f,""+tp,13,top+36,-1);g.drawCenteredString(f,"%",13,top+46,orange);
        int row=g.guiHeight()-87;
        if(HELP.isDown()){
            row=Math.max(9,Math.min(g.guiHeight()/2-68,y-128));
            g.fill(mid-119,row-7,mid+119,row+125,-1);g.fill(mid-117,row-5,mid+117,row+123,0xff060507);
            g.drawString(f,Party.NAME[r]+"   LV "+Growth.level(p)+"   SP "+Growth.available(p),mid-110,row,Party.COLOR[r],false);
            row+=16;
        }
        for(var skill:Skills.list(r)){
            int left=Growth.left(p,skill.name());String k=binding(skill);
            if(HELP.isDown()){
                g.drawString(f,f.plainSubstrByWidth(k,38),mid-110,row,orange,false);
                g.drawString(f,Component.translatable(skill.key()),mid-69,row,-1,false);
                int cost=skill.price(p);
                if(cost!=0)g.drawString(f,(cost<0?"+":"")+Math.abs(cost)+"",mid+34,row,tp<cost?0xffff5577:Party.COLOR[0],false);
                g.drawString(f,left>0?clock(left):Component.translatable("twoworlds.ready").getString(),mid+67,row,left>0?orange:0xff77ff88,false);
                row+=12;
            }else if(left>0){
                int x=g.guiWidth()-62;g.fill(x,row-2,x+58,row+10,0xdf000000);
                g.drawString(f,f.plainSubstrByWidth(k,25),x+2,row,Party.COLOR[r],false);
                g.drawString(f,clock(left),x+55-f.width(clock(left)),row,-1,false);row-=14;
            }
        }
        if(HELP.isDown())return;
        int shift=Growth.left(p,"shift");
        if(shift>0)g.drawCenteredString(f,SHIFT.getTranslatedKeyMessage().getString()+" "+clock(shift),mid,y-21,Party.COLOR[r]);
        long stamp=(long)p.getAttributeValue(Party.TEST);
        if(stamp>0){
            int t=(int)(p.level().getGameTime()-stamp/32);
            int yy=y-40;g.fill(mid-85,yy-3,mid+85,yy+15,-1);g.fill(mid-83,yy-1,mid+83,yy+13,0xff010205);
            g.fill(mid-16,yy,mid+17,yy+12,0xff22ac95);
            int x=mid-80+5*Math.clamp(t,0,32);g.fill(x-2,yy-5,x+2,yy+17,0xffffed57);
            g.drawCenteredString(f,binding(Skills.values()[(int)(stamp%32)-1]),mid,yy-16,-1);
        }else if(selection!=null&&!direct){
            for(int i=0;i<3;i++){
                int x=mid-w*3/2+w*i;g.fill(x,y-25,x+w-1,y-9,0xee000000);
                if(target==i)SoulScreen.heart(g,x+6,y-20);
                g.drawCenteredString(f,Party.NAME[i],x+w/2,y-21,selection==Skills.REVIVE&&!Party.downClient(p,i)?0xff777777:Party.COLOR[i]);
            }
            g.drawCenteredString(f,binding(selection)+"  •  "+Component.translatable(selection.key()).getString(),mid,y-38,-1);
        }else if(aiming)g.drawCenteredString(f,binding(Skills.THROW)+"   "+power+"/10   •   Shift / Space",mid,y-20,Party.COLOR[1]);
        else if(Party.ultimate(p))g.drawCenteredString(f,"✦  "+clock((int)(p.getAttributeValue(Party.END)-p.level().getGameTime())),mid,y-22,0xffffee65);
    }
}
