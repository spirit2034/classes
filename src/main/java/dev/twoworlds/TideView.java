package dev.twoworlds;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static dev.twoworlds.Choreo.*;
import static dev.twoworlds.Salon.*;

final class TideView extends Screen {
    static final Minecraft MC=Minecraft.getInstance();
    static final ResourceLocation SKIN=TwoWorlds.tex("furina");
    static final int GOLD=0xfff2cd85,BLUE=0xff53bdff,ICE=0xffa7fff4,NIGHT=0xe6091834;
    static int color(Player p){return light(p)?ICE:BLUE;}
    TideView(){super(Component.literal("Furina"));}
    public boolean isPauseScreen(){return false;}
    static void send(int action){PacketDistributor.sendToServer(new Skills.Cast(100,action));}
    static void input(Player p){
        while(TwoWorlds.SHIFT.consumeClick())send(0);
        while(TwoWorlds.KEYS[0].consumeClick())send(1);
        while(TwoWorlds.KEYS[1].consumeClick())send(3);
        while(TwoWorlds.KEYS[8].consumeClick())send(2);
        while(TwoWorlds.TREE.consumeClick())MC.setScreen(new TideView());
        for(var k:TwoWorlds.KEYS)while(k.consumeClick()){}
    }
    static String cd(int left){return left<=0?"◆":TwoWorlds.clock(left);}
    static void hud(RenderGuiLayerEvent.Pre e,Player p){
        if(!e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR)||MC.options.hideGui)return;
        var g=e.getGuiGraphics();var font=MC.font;int x=6,y=7,c=color(p);
        boolean live=show(p);
        int energy=(int)val(p,ENERGY),t=age(p,CAST);
        String label=light(p)?"ПНЕВМА":"УСИЯ";
        g.fill(x,y,x+88,y+52,NIGHT);g.fill(x,y,x+1,y+52,c);
        g.fill(x+2,y,x+86,y+1,0x986994bd);
        g.drawString(font,label,x+6,y+5,c,false);
        String value=energy+"/60";
        g.drawString(font,value,x+82-font.width(value),y+5,energy==60?GOLD:-1,false);
        g.fill(x+6,y+16,x+82,y+19,0xff2e4266);g.fill(x+6,y+16,x+6+energy*76/60,y+19,c);
        g.drawString(font,TwoWorlds.binding(Skills.SLASH)+" "+cd((int)(val(p,RCD)-now(p))),x+6,y+25,-1,false);
        g.drawString(font,TwoWorlds.binding(Skills.ULT)+" "+cd((int)(val(p,UCD)-now(p))),x+46,y+25,GOLD,false);
        g.drawString(font,TwoWorlds.KEYS[1].getTranslatedKeyMessage().getString()+"  Прибой  "+cd(100-age(p,WAVE)),x+6,y+38,c,false);
        if(age(p,BLADE)<200 && val(p,HITS)>0)for(int i=0;i<val(p,HITS);i++)
            g.fill(x+3+i*14,y-5,x+14+i*14,y-3,GOLD);
        if(t<600)g.fill(x+1,y+50,x+1+(600-t)*86/600,y+52,c);
        if(live){
            int m=Math.max(166,g.guiWidth()/2);
            g.fill(m-68,6,m+68,25,NIGHT);
            g.drawCenteredString(font,"✦  "+(int)fans(p)+" / "+cap(p)+"   "+TwoWorlds.clock(360-age(p,SHOW)),m,10,GOLD);
            g.fill(m-66,21,m-66+(int)(132*fans(p)/cap(p)),23,c);
        }
        if(TwoWorlds.HELP.isDown()){
            int a=g.guiWidth()/2-105,b=g.guiHeight()/2-46;
            g.fill(a,b,a+210,b+80,NIGHT);
            String[] tips={TwoWorlds.SHIFT.getTranslatedKeyMessage().getString()+"   Смена формы",
                TwoWorlds.binding(Skills.SLASH)+"   Салон   ·   30 с",TwoWorlds.binding(Skills.ULT)+"   Фанфары   ·   60 энергии",
                TwoWorlds.TREE.getTranslatedKeyMessage().getString()+"   Созвездия   ·   C"+rank(p),"Shift   Нырнуть под воду"};
            for(int i=0;i<tips.length;i++)g.drawString(font,tips[i],a+11,b+9+i*13,i==0?c:-1,false);
        }
    }
    private static final String[] TITLES={"Месье Юшер","Сюрприз-Шевальмарен","Мадемуазель Крабалетта","Певица многих вод"};
    private static final String[] ACTIONS={"Гидроатака  •  2,9 с","Гидроатака  •  1,2 с","Урон по области  •  4,8 с","Лечение  •  2 с"};
    int focus=-1;
    float yaw,tilt;
    void select(int id){
        focus=Math.floorMod(id,4);
        yaw=0;tilt=focus==2?-.09f:0;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(focus<0||button!=0)return super.mouseDragged(x,y,button,dx,dy);
        yaw+=dx*.021f;tilt=Math.clamp(tilt+(float)dy*.016f,-.78f,.78f);return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(focus<0||dy==0)return super.mouseScrolled(x,y,dx,dy);
        select(focus+(dy<0?1:-1));return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&Math.abs(y-(height/2+78))<10&&Math.abs(x-width/2)<139){
            if(focus<0)select(0);else focus=-1;
            return true;
        }
        if(focus>=0&&button==0&&Math.abs(y-height/2)<25&&Math.abs(x-width/2)>101&&Math.abs(x-width/2)<146){
            select(focus+(x>width/2?1:-1));return true;
        }
        return super.mouseClicked(x,y,button);
    }
    void exhibit(GuiGraphics g,int x,int y){
        int cx=x+148,cy=y+96;
        g.drawString(font,"0"+(focus+1)+" / 04",x+12,y+11,GOLD,false);
        g.drawCenteredString(font,TITLES[focus],cx,y+11,0xffdeffff);
        g.fill(x+12,y+24,x+284,y+25,0xff395d86);
        g.drawCenteredString(font,"◀",x+22,cy-6,GOLD);
        g.drawCenteredString(font,"▶",x+274,cy-6,GOLD);
        g.drawCenteredString(font,ACTIONS[focus],cx,y+150,ICE);
        g.drawCenteredString(font,"Tab  •  Созвездия",cx,y+171,GOLD);
        g.flush();
        PoseStack pose=g.pose();pose.pushPose();
        float scale=switch(focus){case 1->137;case 2->98;case 3->76;default->86;};
        double clock=(MC.level.getGameTime()%24000)+MC.getTimer().getGameTimeDeltaPartialTick(false);
        pose.translate(cx,cy-9+(focus==2?9:0)+1.8*Math.sin(clock*.114),170);
        pose.scale(scale,-scale,scale);
        pose.mulPose(Axis.XP.rotation(tilt));pose.mulPose(Axis.YP.rotation(yaw+.13f*(float)Math.sin(clock*.052)));
        var buffers=MC.renderBuffers().bufferSource();
        var model=new PlayersOfTheTide(pose,buffers,clock,true);
        model.perform(focus,envelope((float)(clock%60),22,9,11));
        pose.popPose();
        buffers.endBatch(net.minecraft.client.renderer.RenderType.debugQuads());
    }
    public boolean keyPressed(int k,int scan,int mod){
        if(k==org.lwjgl.glfw.GLFW.GLFW_KEY_TAB){if(focus<0)select(0);else focus=-1;return true;}
        if(focus>=0&&(k==org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT||k==org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT)){
            select(focus+(k==org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT?1:-1));return true;
        }
        if(TwoWorlds.TREE.matches(k,scan)){onClose();return true;}
        return super.keyPressed(k,scan,mod);
    }
    public void render(GuiGraphics g,int mx,int my,float pt){
        var p=MC.player;if(p==null||!on(p)){onClose();return;}
        int x=width/2-148,y=height/2-96,c=color(p);
        g.fill(0,0,width,height,0x98020a20);
        g.fill(x,y,x+296,y+192,GOLD);g.fillGradient(x+1,y+1,x+295,y+191,0xff173966,0xff071325);
        if(focus>=0){exhibit(g,x,y);return;}
        g.drawString(font,"FURINA   /   C"+rank(p),x+14,y+12,GOLD,false);
        String n=(int)val(p,STARS)+"  ✦";
        g.drawString(font,n,x+280-font.width(n),y+12,c,false);
        String[] lines={"Старт +150, предел 400","Фанфары ×3,5, избыток даёт HP","Бонусы ульты +24%","Призывы дают энергию","Урон и лечение салона +22%","Гидроинфузия на 6 ударов"};
        g.fill(x+25,y+40,x+26,y+150,0xff497297);
        for(int i=1;i<=6;i++){
            int row=y+16+i*22,col=rank(p)>=i?GOLD:rank(p)+1==i?c:0xff95b1cd;
            g.fill(x+18,row-3,x+33,row+11,0xff10213d);
            g.drawCenteredString(font,"C"+i,x+25,row,col);
            g.drawString(font,lines[i-1],x+44,row,col,false);
            String limit=""+LEVELS[i];
            g.drawString(font,limit,x+280-font.width(limit),row,col,false);
        }
        g.drawCenteredString(font,"Победы открывают звёзды   •   Tab — салон",width/2,y+171,c);
    }
    record Gesture(float w,float raise,float sweep,float tilt,float bow,float other,float roll){}
    static Gesture gesture(Player p){
        float pt=MC.getTimer().getGameTimeDeltaPartialTick(false);
        float u=age(p,SHOW)+pt,c=age(p,CAST)+pt,b=age(p,CHANGE)+pt;
        float wave=age(p,WAVE)+pt;
        if(wave<20){
            float sweep=ease(wave,6,11);
            return new Gesture(envelope(wave,20,6,9),2.15f-.8f*sweep,.85f-1.65f*sweep,
                -.44f+.76f*sweep,.24f*sweep,.65f+.44f*sweep,.38f);
        }
        long step=(long)val(p,STEP);
        float t=now(p)-(step>>2)+pt;
        if(t<10&&step>0){
            int i=(int)(step&3);float s=i%2==0?1:-1,k=ease(t,1,5),a=s*(1-2*k);
            return new Gesture(envelope(t,10,1.4f,4),i==2?1.52f:1.58f+.49f*a,i==2?-.08f:a*.86f,-.46f*a,.16f,.53f,i==3?.97f:.31f);
        }
        if(u<30){
            float lift=ease(u,3,17),open=ease(u,14,24);
            return new Gesture(envelope(u,30,5,7),1.1f+1.5f*lift-.84f*open,-.6f+open,.38f-.69f*open,.3f-.53f*lift,1.03f+open,.19f+.91f*open);
        }
        if(b<16){
            float k=ease(b,2,12);
            return new Gesture(envelope(b,16,3,5),1.31f+.64f*k,-.7f+1.22f*k,.46f-.9f*k,.33f-.43f*k,.8f+.45f*k,.62f);
        }
        if(c<23){
            float k=ease(c,4,14);
            return new Gesture(envelope(c,23,6,8),1.05f+1.27f*k,-.42f+1.3f*k,-.36f+.68f*k,.31f-.48f*k,.44f+.4f*k,.78f);
        }
        return null;
    }
    static void body(Player p,PlayerModel<?> m){
        Gesture a=gesture(p);if(a==null)return;
        int s=p.getMainArm()==HumanoidArm.RIGHT?1:-1;float w=a.w;
        var main=s==1?m.rightArm:m.leftArm;var off=s==1?m.leftArm:m.rightArm;
        m.head.xRot+=a.bow*w;m.body.yRot+=s*a.tilt*w;m.body.xRot+=a.bow*.65f*w;
        main.xRot+=(-a.raise-main.xRot)*w;main.yRot+=(s*a.sweep-main.yRot)*w;main.zRot+=s*a.roll*w;
        off.xRot+=(-a.other-off.xRot)*w;off.zRot-=s*a.roll*.8f*w;
        m.rightArm.z+=5*(float)Math.sin(s*a.tilt*w);m.leftArm.z-=5*(float)Math.sin(s*a.tilt*w);
        m.leftLeg.xRot-=.24f*w;m.rightLeg.xRot+=.24f*w;layers(m);
    }
    static void hand(Player p,InteractionHand h,PoseStack pose){
        Gesture a=gesture(p);if(a==null)return;
        float w=a.w;boolean main=h==InteractionHand.MAIN_HAND;
        int s=(p.getMainArm()==HumanoidArm.RIGHT)==main?1:-1;
        pose.translate(s*(.56+w*(main?.26*a.sweep-.1:-.11)),-.52+.16*w*((main?a.raise:a.other)-.75),-.72-.15*w);
        pose.mulPose(Axis.ZP.rotationDegrees(s*(main?42*a.sweep:16*a.roll)*w));
        pose.mulPose(Axis.XP.rotationDegrees((main?21-17*a.raise:-9)*w));
        pose.translate(-s*.56,.52,.72);
    }
}
