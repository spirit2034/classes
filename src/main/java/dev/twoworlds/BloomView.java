package dev.twoworlds;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static dev.twoworlds.Bloom.*;
import static dev.twoworlds.Salon.*;
import static dev.twoworlds.TwoWorlds.*;

final class BloomView {
    static final String[] names={"Прыжки","Прицел","Ножи","Печать","Рывок","Сковорода","Jarona","Шаг","Омега","","San Francisco","Полёт"};
    static final ResourceLocation[] art=java.util.stream.Stream.of("blue","yellow","aqua","seth","orange","green","flowery","omega").map(s->tex("flowers/"+s)).toArray(ResourceLocation[]::new);
    static ResourceLocation skin(Player p){
        return art[omega(p)&&age(p,OMEGA)>=43?7:6];
    }
    static boolean jumpHeld,wasGrounded;
    static void send(int i){PacketDistributor.sendToServer(new Skills.Cast(101,i));}
    static void input(){
        var mc=Minecraft.getInstance();var p=mc.player;
        var keys=java.util.List.of(KEYS[0],KEYS[7],KEYS[8],SHIFT,KEYS[1],KEYS[2],KEYS[3],KEYS[4]);
        for(int i=0;i<keys.size();i++)while(keys.get(i).consumeClick())send(i);
        boolean jump=mc.options.keyJump.isDown();
        if(jump&&!jumpHeld&&!wasGrounded&&active(p)&&val(p,PAIR)==0&&!p.onGround())send(8);
        jumpHeld=jump;wasGrounded=p.onGround();
        if(active(p)&&val(p,PAIR)==1&&KEYS[1].isDown()&&left(p,2)==0)send(4);
        if(age(p,RUN)<70&&age(p,DASH)>=14&&age(p,OMEGA)>=INTRO&&!p.isPassenger()){
            var forward=net.minecraft.world.phys.Vec3.directionFromRotation(0,p.getYRot());
            var side=net.minecraft.world.phys.Vec3.directionFromRotation(0,p.getYRot()-90);
            var dir=forward.scale(p.input.forwardImpulse).add(side.scale(p.input.leftImpulse));
            p.setDeltaMovement(dir.normalize().scale(.49).add(0,jump?.18:p.isShiftKeyDown()?-.2:0,0));
            p.fallDistance=0;
        }
        for(var k:KEYS)while(k.consumeClick()){}
        while(TREE.consumeClick()){}
    }
    static String label(Player p,int key,int i){
        return KEYS[key].getTranslatedKeyMessage().getString()+" "+names[i]+(left(p,i)>0?" "+clock(left(p,i)):"");
    }
    static void hud(RenderGuiLayerEvent.Pre e,Player p){
        if(!e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR)||Minecraft.getInstance().options.hideGui)return;
        var g=e.getGuiGraphics();var f=Minecraft.getInstance().font;
        if(HELP.isDown()){
            int x=(g.guiWidth()-286)/2,y=(g.guiHeight()-148)/2;
            g.fill(x,y,x+286,y+148,0xf30e0d20);
            g.drawCenteredString(f,"OMEGA FLOWERY",x+143,y+9,0xffffdb76);
            String[] detail={"Blue · Прыжки","Yellow · Прицел","Aqua · Ножи","Seth · Печать","Orange · Jarona","Green · Яичница"};
            String[] hint={"Два в воздухе","Ещё раз — залп","Удерживай клавишу","Урон +40%","Сама атакует","Лечит союзников"};
            for(int i=0;i<6;i++){
                int u=x+7+i%2*138,v=y+25+i/2*32;
                if(omega(p)&&i/2==(int)val(p,PAIR))g.fill(u-2,v-2,u+133,v+26,0xff302a4a);
                g.fill(u,v,u+1,v+24,0xff000000|colors[i]);
                for(int layer:new int[]{8,40})g.blit(art[i],u+5,v+2,20,20,layer,8,8,8,64,64);
                g.drawString(f,detail[i],u+29,v+2,0xff000000|colors[i],false);
                g.drawString(f,hint[i],u+29,v+14,0xffdfdae8,false);
            }
            String help=SHIFT.getTranslatedKeyMessage().getString()+"  Смена пары     "+
                KEYS[1].getTranslatedKeyMessage().getString()+"  Левый     "+KEYS[2].getTranslatedKeyMessage().getString()+"  Правый";
            g.drawCenteredString(f,help,x+143,y+129,-1);
            return;
        }
        boolean o=omega(p);int a=(int)val(p,PAIR)*2;
        int v=o?LIFE-age(p,OMEGA):(int)val(p,METER);
        String top=o?"Ω  "+clock(v)+"   "+SHIFT.getTranslatedKeyMessage().getString()+"  "+(a/2+1)+"/3":
            "FLOWERY   "+KEYS[8].getTranslatedKeyMessage().getString()+" Ω "+v+"%"+(left(p,8)>0?"  "+clock(left(p,8)):"");
        String row=label(p,0,6)+"   "+label(p,7,7);
        String one=a==0?"↑ ×"+(2-(int)val(p,JUMPS)):label(p,1,a),two=label(p,2,a+1);
        if(a==0&&val(p,GUN)>0)two=two.replace("Прицел","Выстрел");
        String air=label(p,3,10)+"   "+label(p,4,11);
        if(age(p,FLY)<span(p))air=label(p,3,10)+"   ✦ "+clock(span(p)-age(p,FLY));
        if(age(p,RUN)<70)air="San Francisco  "+clock(70-age(p,RUN));
        int w=Math.max(132,Math.max(f.width(row),Math.max(f.width(top),o?f.width(one+"   "+two):0))+14);
        w=Math.max(w,f.width(air)+14);
        g.fill(6,7,6+w,o?69:57,0xdf100f21);
        g.drawString(f,top,12,12,0xffffdb76,false);
        g.fill(12,23,w,25,0xff463955);g.fill(12,23,12+(w-12)*v/(o?LIFE:100),25,0xffffba52);
        g.drawString(f,row,12,30,-1,false);
        g.drawString(f,air,12,o?56:43,0xffaddefc,false);
        if(o){
            g.drawString(f,one,12,43,0xff000000|colors[a],false);
            g.drawString(f,two,w-f.width(two),43,0xff000000|colors[a+1],false);
        }
    }
}
