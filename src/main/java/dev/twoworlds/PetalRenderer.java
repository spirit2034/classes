package dev.twoworlds;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import static java.lang.Math.*;
import static dev.twoworlds.Bloom.*;
import static dev.twoworlds.Salon.*;
import static dev.twoworlds.Choreo.ease;

final class PetalRenderer extends EntityRenderer<Petal>{
    static final int GOLD=0xffc641, INK=0x251846,BRASS=0xc87332,WHITE=0xfff8db;
    static PlayerModel<AbstractClientPlayer> model;
    PetalRenderer(EntityRendererProvider.Context c){super(c);}
    public ResourceLocation getTextureLocation(Petal e){return BloomView.art[4];}
    public boolean shouldRender(Petal p,Frustum f,double x,double y,double z){
        return p.kind()==3?f.isVisible(p.getBoundingBox().inflate(6)):super.shouldRender(p,f,x,y,z);
    }
    static void doll(PoseStack s,MultiBufferSource b,int id,double t,float yaw,float scale,float action){
        if(model==null)model=new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER),false);
        var m=model;
        for(var part:new net.minecraft.client.model.geom.ModelPart[]{m.head,m.body,m.leftArm,m.rightArm,m.leftLeg,m.rightLeg})part.resetPose();
        m.setAllVisible(true);m.young=false;
        float breath=(float)sin(t*.12+id),wave=(float)cos(t*.1+id);
        m.head.zRot=.095f*wave;m.head.yRot=.24f*breath;
        m.leftArm.zRot=-.19f-.12f*wave;m.rightArm.zRot=.19f+.12f*wave;
        m.rightArm.xRot=-.18f+.14f*breath-action*1.55f;m.leftArm.xRot=-.28f-.21f*breath;
        m.rightLeg.xRot=.22f*wave;m.leftLeg.xRot=-.22f*wave;
        if(id==0){m.leftArm.zRot=-1.35f+.25f*wave;m.rightArm.zRot=-m.leftArm.zRot;m.leftLeg.zRot=-.48f;}
        if(id==3){m.leftArm.xRot=-1.1f-action*.6f;m.rightArm.xRot=-1.1f-action*.6f;}
        if(id==4){m.leftArm.xRot=-1.35f;m.rightArm.xRot=-1.12f-.55f*action;m.body.xRot=.42f*action;}
        if(id==5)m.leftArm.xRot=-.63f+wave*.26f;
        Choreo.layers(m);
        s.pushPose();s.mulPose(Axis.YP.rotationDegrees(180-yaw));
        s.translate(0,1.501*scale,0);s.scale(-scale,-scale,scale);
        m.renderToBuffer(s,b.getBuffer(RenderType.entityTranslucent(BloomView.art[id])),0xf000f0,OverlayTexture.NO_OVERLAY,-1);
        s.popPose();
    }
    static void company(Player p,PoseStack s,MultiBufferSource b,Vec3 camera,float pt,boolean first){
        if(!omega(p))return;
        float t=age(p,OMEGA)+pt,time=p.tickCount+pt;
        var pos=p.getPosition(pt);
        int pair=(int)val(p,PAIR);
        boolean orange=pair==2&&!p.level().getEntitiesOfClass(Petal.class,p.getBoundingBox().inflate(26),e->e.owner()==p.getId()&&e.kind()==4).isEmpty();
        for(int i=0;i<6;i++){
            if(t>=INTRO&&i/2!=pair||orange&&i==4)continue;
            double angle=2*PI*i/6+t*.145;
            Vec3 orbit=pos.add(2*cos(angle),.65+.41*sin(angle*2),2*sin(angle));
            var idle=Petal.flank(p,i,pos).add(0,.1*sin(time*.13+i),0);
            if(first)idle=idle.add(Vec3.directionFromRotation(0,p.getYRot()).scale(1.85)).add(0,.24,0);
            var at=orbit.lerp(idle,ease(t,41,52)).subtract(camera);
            float size=(i==4?.56f:.72f)*ease(t,0,9)*(i/2==pair?1:1-ease(t,41,51));
            if(first){
                size*=.63f*ease((float)at.length(),.72f,1.5f);
                if(size<.01f)continue;
            }
            float act=move(p)==i?Choreo.envelope(age(p,START)+pt,lengths[i],2,3):0;
            if(move(p)==9)size*=.3f+.7f*ease(age(p,START)+pt,0,9);
            s.pushPose();s.translate(at.x,at.y,at.z);
            doll(s,b,i,time,p.getViewYRot(pt)+(float)(-angle*57.3)*(1-ease(t,40,52)),size,act);
            s.popPose();
        }
        if(val(p,GUN)>0&&pair==0){
            Vec3 origin=muzzle(p,pos),hit=aim(p,p.getEyePosition(pt),p.getViewVector(pt)).pos();
            Vec3 d=hit.subtract(origin).normalize(),q=origin.subtract(camera);
            var m=new PlayersOfTheTide(s,b,time,true);
            m.push(q.x,q.y,q.z);m.turn(atan2(d.x,d.z));m.pitch(-atan2(d.y,d.horizontalDistance()));
            float recoil=age(p,GUN)>6&&left(p,1)>0?ease(left(p,1)-pt,5,12):0;
            m.push(0,0,-.28*recoil);m.pitch(-.19*recoil);
            // Oversized celestial six-petal silhouette.
            m.rod(new Vec3(0,0,-.6),new Vec3(0,0,1.64),.27,.19,INK,BRASS);
            m.rod(new Vec3(0,0,1.42),new Vec3(0,0,1.58),.31,.31,BRASS,GOLD);
            m.rod(new Vec3(0,0,-.76),new Vec3(0,0,-.6),.34,.37,GOLD,INK);
            m.rod(new Vec3(0,-.13,-.48),new Vec3(0,-.94,-.86),.25,.18,BRASS,INK);
            m.rod(new Vec3(0,.21,.05),new Vec3(0,.21,1.56),.1,.07,GOLD,WHITE);
            for(int i=0;i<6;i++){
                m.push(0,0,0);m.roll(i*PI/3+recoil);
                m.orb(.32,0,-.14,.15,.15,.48,i%2==0?GOLD:BRASS);
                m.orb(.24,0,1.55,.11,.095,.16,GOLD);m.pop();
            }
            m.bead(0,0,1.64,.14,0xffef92);m.pop();m.pop();
            Vec3 v=hit.subtract(camera).subtract(p.getViewVector(pt).scale(.16));
            double r=.19+min(.52,v.length()*.017);
            m.push(v.x,v.y,v.z);m.turn(-toRadians(p.getViewYRot(pt)));m.pitch(toRadians(p.getViewXRot(pt)));
            for(int i=0;i<32;i++){
                double a=i*PI/16,h=a+PI/16;
                m.rod(new Vec3(cos(a)*r,sin(a)*r,0),new Vec3(cos(h)*r,sin(h)*r,0),.032*r,.032*r,GOLD,WHITE);
                if(i%8==0)m.rod(new Vec3(cos(a)*r*.65,sin(a)*r*.65,0),new Vec3(cos(a)*r*1.33,sin(a)*r*1.33,0),.06*r,.04*r,WHITE,GOLD);
            }
            m.pop();
        }
    }
    static Vec3 at(double a,double r){return new Vec3(cos(a)*r,0,sin(a)*r);}
    static void eye(PlayersOfTheTide m,double x,double z,double r,double t){
        m.push(x,.05,z);m.orb(0,0,0,r,.039,.53*r,0xf4cbff);
        m.orb(.24*r*sin(t*.09),.04,0,.26*r,.044,.45*r,0x43166b);
        m.bead(.24*r*sin(t*.09),.09,0,.08*r,0xff76f5);m.pop();
    }
    public void render(Petal e,float yaw,float pt,PoseStack s,MultiBufferSource b,int light){
        float t=e.tickCount+pt;
        Vec3 d=e.getDeltaMovement();
        if(e.kind()==4){
            s.pushPose();s.translate(0,-.69,0);
            doll(s,b,4,t,(float)toDegrees(atan2(-d.x,d.z)),.66f,1);s.popPose();return;
        }
        var m=new PlayersOfTheTide(s,b,t,true);
        m.push(0,0,0);
        switch(e.kind()){
            case 2->{
                if(e.tickCount<2&&e.owner()==Minecraft.getInstance().player.getId()){m.pop();return;}
                m.turn(atan2(d.x,d.z));m.pitch(-atan2(d.y,d.horizontalDistance()));m.roll(t*.37);
                m.rod(new Vec3(0,0,-.53),Vec3.ZERO,.062,.066,INK,0x326388);
                m.orb(0,0,0,.24,.06,.065,0xff3855);
                s.scale(1,.25f,1);m.rod(Vec3.ZERO,new Vec3(0,0,.86),.18,.004,0x42e6ec,0xffffff);
            }
            case 3->{
                float size=ease(t,0,9)*(1-ease(t,192,201));
                s.scale(size,1,size);
                for(int i=0;i<72;i++)m.rod(at(i*PI/36,5.5),at((i+1)*PI/36,5.5),.044,.044,0x9038ef,0xff82ff);
                for(int i=0;i<5;i++){
                    Vec3 a=at(i*2*PI/5,5.36);
                    m.rod(a,at((i+2)*2*PI/5,5.36),.06,.06,0xbd54eb,0xf296ff);
                    eye(m,a.x*.78,a.z*.78,.65,t+i*8);
                }
                eye(m,0,0,1.52,t);
            }
            case 5->{
                m.roll(.15*sin(t*PI/3));m.pitch(.17+.12*sin(t*PI/3));
                m.orb(0,0,0,1.32,.15,1.32,INK);
                m.ring(0,1.23,.34,1.4,INK,0x91cb99,28);
                m.ring(.34,1.4,.04,1.18,0xa1ef97,INK,28);
                m.rod(new Vec3(1,0,0),new Vec3(2.75,.28,0),.12,.16,0x597383,0x215144);
                m.orb(0,.23,0,.55,.05,.47,WHITE);m.bead(0,.24,0,.22,GOLD);
            }
            case 6->{m.roll(t*.13);m.orb(0,0,0,.33,.055,.25,WHITE);m.orb(0,.05,0,.125,.095,.12,GOLD);}
            case 7->{
                float k=(.45f+.55f*ease(t,0,3))*(1-ease(t,9,18));s.scale(k,k,k);
                m.turn(t*.042);
                for(int i=0;i<8;i++){m.turn(PI/4);m.orb(.39,0,0,.32,.055,.15,i%2==0?0xff8b50:0xffce57);}
                m.orb(0,.04,0,.24,.09,.24,WHITE);
            }
        }
        m.pop();
    }
}
