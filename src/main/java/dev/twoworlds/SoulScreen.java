package dev.twoworlds;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

final class SoulScreen extends Screen {
    static final int CYAN=0xff36edff,GOLD=0xffffd852;
    static final int[] colors={CYAN,0xffff9339,0xff68ee98,0xfffc69ca,0xffbbb1ff};
    static final Growth.Perk[] perks=Growth.Perk.values();
    private int selected;
    private double oldX=-1,oldY=-1;
    private long nextPress;
    SoulScreen(){super(Component.translatable("key.twoworlds.tree"));}
    public boolean isPauseScreen(){return false;}
    static void heart(GuiGraphics g,int x,int y){
        for(int i=0;i<Stage.SHAPE.length;i++)for(int j=0;j<8;j++)
            if(Stage.SHAPE[i].charAt(j)=='1')g.fill(x+j,y+i,x+j+1,y+i+1,0xffff2941);
    }
    int row(double x,double y){
        double v=y-height/2+40;
        return Math.abs(x-width/2)<130 && v>=0 && v<100?(int)v/20:-1;
    }
    void buy(){
        var p=minecraft.player;
        if(p==null || Growth.available(p)==0 || perks[selected].rank(p)>=4 || System.nanoTime()<nextPress)return;
        nextPress=System.nanoTime()+250000000;
        PacketDistributor.sendToServer(new Growth.Choose(selected));
    }
    public boolean mouseClicked(double x,double y,int button){
        int i=row(x,y);
        if(i>=0 && button==0){selected=i;buy();return true;}
        return super.mouseClicked(x,y,button);
    }
    public boolean keyPressed(int key,int scan,int mods){
        if(TwoWorlds.TREE.matches(key,scan)){onClose();return true;}
        if(key==GLFW.GLFW_KEY_UP || key==GLFW.GLFW_KEY_DOWN){
            selected=Math.floorMod(selected+(key==GLFW.GLFW_KEY_UP?-1:1),perks.length);return true;
        }
        if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_SPACE){buy();return true;}
        return super.keyPressed(key,scan,mods);
    }
    public void render(GuiGraphics g,int mx,int my,float pt){
        var p=minecraft.player;
        if(p==null || !Forms.enabled(p) || Motion.of(p)==Motion.SOUL){onClose();return;}
        if(mx!=oldX || my!=oldY){oldX=mx;oldY=my;if(row(mx,my)>=0)selected=row(mx,my);}
        int x=width/2-138,y=height/2-91,lv=Growth.level(p),points=Growth.available(p);
        g.fill(0,0,width,height,0xa0000012);
        g.fill(x,y,x+276,y+182,-1);
        g.fill(x+2,y+2,x+274,y+180,0xff050409);
        g.blit(TwoWorlds.skin(p),x+10,y+9,24,24,8,8,8,8,64,64);
        g.blit(TwoWorlds.skin(p),x+10,y+9,24,24,40,8,8,8,64,64);
        g.drawString(font,Party.NAME[Party.role(p)],x+42,y+10,Party.COLOR[Party.role(p)],false);
        g.drawString(font,"LV "+lv,x+83,y+10,-1,false);
        g.drawString(font,"ATK +"+(lv-1)*2+"%",x+135,y+10,-1,false);
        String sp="SP "+points;
        g.drawString(font,sp,x+264-font.width(sp),y+10,GOLD,false);
        int exp=Growth.xp(p),lo=Growth.threshold(lv),hi=Growth.threshold(lv+1);
        g.drawString(font,lv==Growth.MAX?"EXP MAX":"EXP "+exp+"/"+hi,x+42,y+25,-1,false);
        g.fill(x+135,y+26,x+264,y+31,0xff403047);
        g.fill(x+135,y+26,x+135+(lv==Growth.MAX?129:129*(exp-lo)/(hi-lo)),y+31,CYAN);
        g.fill(x+10,y+41,x+266,y+42,0xff646071);
        for(int i=0;i<perks.length;i++){
            int yy=y+51+i*20,r=perks[i].rank(p);
            if(i==selected){
                g.fill(x+7,yy,x+269,yy+18,0xff261b34);
                heart(g,x+12,yy+6);
            }
            var title=Component.translatable("twoworlds.perk."+(i+5*Party.role(p)));
            g.drawString(font,title,x+26,yy+5,i==selected?GOLD:colors[i],false);
            for(int j=0;j<4;j++)g.fill(x+214+j*13,yy+6,x+224+j*13,yy+12,j<r?colors[i]:0xff574c67);
        }
        g.fill(x+10,y+155,x+266,y+156,0xff646071);
        var hint=Component.translatable(perks[selected].rank(p)==4?"twoworlds.max":points==0?"twoworlds.earn":"twoworlds.buy");
        g.drawCenteredString(font,hint,width/2,y+163,points==0?-1:GOLD);
    }
}
