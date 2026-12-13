package dev.twoworlds;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import static dev.twoworlds.Choreo.*;

// Render transient companions without adding entities to the world.
final class Stage {
    static final Minecraft MC=Minecraft.getInstance();
    static final ResourceLocation SUSIE=ResourceLocation.fromNamespaceAndPath("twoworlds","textures/susie.png");

    static PlayerModel<AbstractClientPlayer> wide,slim;
    static final java.util.Map<Player,Vec3> anchors=new java.util.WeakHashMap<>();
    static void register(){
        NeoForge.EVENT_BUS.addListener(Stage::level);
        NeoForge.EVENT_BUS.addListener(Stage::overlay);
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Pre e)->{
            var p=e.getEntity();
            if(Motion.of(p)==Motion.SOUL)e.setCanceled(true);
            if(Motion.of(p)==Motion.SHIFT){
                float k=1-ease(time(p),0,11);
                e.getPoseStack().translate(0,-.12*k,0);
                e.getPoseStack().mulPose(Axis.YP.rotationDegrees(-19*k));
            }
            if(Motion.of(p)==Motion.FALL)e.getPoseStack().translate(0,-.52*ease(time(p),0,14),0);
            if(Motion.of(p)==Motion.DODGE)e.getPoseStack().translate(0,-.23*envelope(time(p),10,2,5),0);
            if(Motion.of(p)==Motion.HOLD && p.getId()==(int)p.getAttributeValue(Forms.TARGET))
                e.getPoseStack().translate(0,.36*ease(time(p),0,8),0);
        });
    }
    static void level(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || MC.level==null || MC.player==null)return;
        float pt=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        var stack=e.getPoseStack();
        var camera=e.getCamera().getPosition();
        var buffers=MC.renderBuffers().bufferSource();
        for(var p:MC.level.players()){
            if(p.distanceToSqr(MC.player)>48*48 || p.isInvisibleTo(MC.player))continue;
            var clip=Motion.of(p);
            boolean first=p==MC.player&&MC.options.getCameraType().isFirstPerson();
            if(Bloom.on(p)){PetalRenderer.company(p,stack,buffers,camera,pt,first);continue;}
            if(Salon.on(p)){PlayersOfTheTide.render(p,stack,buffers,camera,pt,first);continue;}
            if(Party.ultimate(p)&&Party.role(p)==0){
                float age=(float)(p.level().getGameTime()-(long)p.getAttributeValue(Party.STROKE))+pt;
                if(p.getAttributeValue(Party.STROKE)>0 && age>=0 && age<7)trail(p,stack,buffers,camera,pt,age,first);
            }
            if(clip==Motion.BEAM){
                Vec3 eye=p.getEyePosition(pt),dir=p.getViewVector(pt);
                double len=p.pick(Buster.reach(p),pt,false).getLocation().distanceTo(eye);
                Vec3 start=eye.subtract(camera).add(dir.scale(first?.91:.66)).add(0,first?-.43:-.29,0);
                Vec3 end=eye.subtract(camera).add(dir.scale(len));
                if(len>1)ray(stack,buffers,start,end,p,time(p),first);
                continue;
            }
            if(clip==Motion.ULT){
                if(p!=MC.player || !MC.options.getCameraType().isFirstPerson()){
                    Vec3 pt0=p.getPosition(pt).subtract(camera).add(0,1.2+1.55*envelope(time(p),52,23,12),0);
                    heart(49,(x,y,r,color)->square(stack,buffers,pt0,x*.045f,-y*.045f,r*.045f,color));
                }
                continue;
            }
            if(clip!=Motion.HOLD && clip!=Motion.THROW && clip!=Motion.SOUL)continue;
            boolean soul=clip==Motion.SOUL;
            if(soul && !Forms.enabled(p))continue;
            if(soul && p==MC.player && MC.options.getCameraType().isFirstPerson())continue;

            float t=clip==Motion.HOLD?Math.min(time(p),8):clip==Motion.THROW?8+time(p):soul?soulAge(p):time(p), w=soul?1-ease(t,134,160):envelope(t,24,6,7);
            Vec3 location=p.getPosition(pt);
            if(!soul){
                if(MC.level.getEntity((int)p.getAttributeValue(Forms.TARGET)) instanceof Player ally)location=ally.getPosition(pt);
                if(clip==Motion.HOLD || !anchors.containsKey(p))anchors.put(p,location);
                location=anchors.get(p);
            }
            Vec3 origin=location.subtract(camera);
            float yaw=p.getViewYRot(pt);
            Vec3 forward=Vec3.directionFromRotation(0,yaw);
            Vec3 offset=soul?Vec3.ZERO:clip==Motion.THROW?forward.scale(-.58).add(forward.cross(new Vec3(0,1,0)).scale(.48)):
                forward.scale(p==MC.player && MC.options.getCameraType().isFirstPerson()?1.68:-.48).add(forward.cross(new Vec3(0,1,0)).scale(p==MC.player && MC.options.getCameraType().isFirstPerson()?.98:.27));
            stack.pushPose();
            stack.translate(origin.x+offset.x,origin.y,origin.z+offset.z);
            stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
            if(wide==null){
                wide=new PlayerModel<>(MC.getEntityModels().bakeLayer(ModelLayers.PLAYER),false);
                slim=new PlayerModel<>(MC.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM),true);
            }
            var m=soul&&Party.role(p)==2?slim:wide;
            for(var part:new net.minecraft.client.model.geom.ModelPart[]{m.head,m.leftLeg,m.rightLeg,m.body,m.leftArm,m.rightArm})part.resetPose();
            m.young=false;
            m.setAllVisible(true);
            float drop=0;
            if(soul){
                drop=.54f*w;
                m.body.xRot=.55f*w;m.head.xRot=.87f*w;
                m.head.z-=5*w;m.head.y+=2*w;
                m.rightLeg.xRot=-1.35f*w;m.leftLeg.xRot=1.43f*w;
                m.rightArm.xRot=-.86f*w;m.leftArm.xRot=-.24f*w;
                m.leftArm.zRot=-.15f*w;
            }else{
                float crouch=envelope(t,14,9,5), lift=envelope(t-8,15,5,8);
                drop=.29f*crouch;
                m.body.xRot=.4f*crouch;m.head.xRot=.16f*crouch-.64f*lift;
                m.rightLeg.xRot=-.94f*crouch;m.leftLeg.xRot=.78f*crouch;
                m.rightArm.xRot=m.leftArm.xRot=-1.1f*w-1.62f*lift+.31f*crouch;
                m.rightArm.zRot=.26f*w;m.leftArm.zRot=-.26f*w;
            }
            layers(m);
            float size=soul?.9375f:1.06f;
            stack.translate(0,1.501*size-drop,0);
            stack.scale(-size,-size,size);
            var tex=soul?TwoWorlds.skin(p):SUSIE;
            int alpha=Math.clamp(Math.round(soul?255-162*w:227*w),0,255);
            m.renderToBuffer(stack,buffers.getBuffer(RenderType.entityTranslucent(tex)),0xf000f0,OverlayTexture.NO_OVERLAY,(alpha<<24)|0xffffff);
            stack.popPose();
            if(soul)heart(t,(x,y,r,color)->square(stack,buffers,origin.add(0,1.52,0),x*.034f,-y*.034f,r*.034f,color));
        }
        if(TwoWorlds.aiming && !TwoWorlds.cancelled)arc(stack,buffers,camera,pt);
    }
    static void vertex(VertexConsumer out,PoseStack stack,Vec3 pos,int color){
        out.addVertex(stack.last().pose(),(float)pos.x,(float)pos.y,(float)pos.z).setColor(color);
    }
    static void trail(Player p,PoseStack stack,MultiBufferSource buffers,Vec3 camera,float pt,float age,boolean first){
        var out=buffers.getBuffer(RenderType.debugQuads());
        Vec3 forward=p.getViewVector(pt);
        Vec3 right=Vec3.directionFromRotation(0,p.getViewYRot(pt)+90).scale(p.getMainArm()==HumanoidArm.RIGHT?1:-1);
        Vec3 up=forward.cross(right).normalize().scale(p.getMainArm()==HumanoidArm.RIGHT?-1:1);
        Vec3 base=p.getEyePosition(pt).subtract(camera).add(0,first?-.13:-.38,0);
        double head=ease(age,0,4),tail=ease(age,1,7),radius=first?.71:1.28;
        Vec3 prev=null,inner=null;
        for(int i=0;i<=20;i++){
            double f=i/20.,angle=(tail+(head-tail)*f-.5)*1.94;
            Vec3 dir=forward.scale(Math.cos(angle)).subtract(right.scale(Math.sin(angle)*.83)).subtract(up.scale(Math.sin(angle)*.55));
            Vec3 tip=base.add(dir.scale(radius)),inside=tip.add(up.scale(-Math.sin(Math.PI*f)*(first?.030:.095)));
            if(i>0){
                vertex(out,stack,prev,0xff530017);vertex(out,stack,tip,0xffb00825);
                vertex(out,stack,inside,0xc4520011);vertex(out,stack,inner,0xa433000a);
                vertex(out,stack,inner,0xa433000a);vertex(out,stack,inside,0xc4520011);
                vertex(out,stack,tip,0xffb00825);vertex(out,stack,prev,0xff530017);
            }
            prev=tip;inner=inside;
        }
    }
    static void ray(PoseStack stack,MultiBufferSource buffers,Vec3 start,Vec3 end,Player p,float t,boolean first){
        Vec3 axis=end.subtract(start).normalize();
        Vec3 u=axis.cross(Math.abs(axis.y)>.99?new Vec3(1,0,0):new Vec3(0,1,0)).normalize(),v=axis.cross(u);
        var out=buffers.getBuffer(RenderType.debugQuads());
        int charge=Buster.charge(p),duration=Buster.duration(p);
        double power=envelope(t-charge+2,duration-charge-2,5,7);
        double radius=Buster.radius(p)*power*(1+.024*Math.sin(t*1.4));
        if(t<charge+3){
            float r=(float)(.2*ease(t,0,charge)*(1-ease(t,charge,charge+3)));
            square(stack,buffers,start,0,0,r,0xffff7c18);
            square(stack,buffers,start.subtract(axis.scale(.01)),0,0,r*.63f,0xfffff7af);
        }
        if(power<=0)return;
        double length=end.distanceTo(start);
        // Short flared muzzle, white core, moving compression rings and a softer edge.
        double nozzle=Math.min(length,first?10:5);
        boolean facing=start.dot(axis)<0 && start.cross(axis).length()<radius && -start.dot(axis)<length;
        if(facing){
            // Keep the caster visible when the front camera is inside the ray.
            for(int j=0;j<6;j++){
                double z=(t*.19+j*.65)%3.9;
                double r=.16+z*.36;
                tube(stack,out,u,v,start.add(axis.scale(z)),start.add(axis.scale(z+.08)),r,r+.04,0x99ff9221);
            }
            square(stack,buffers,start,0,0,.14f,0xffffedad);
            return;
        }
        Vec3 neck=start.add(axis.scale(nozzle));
        for(int layer=0;layer<3;layer++){
            double r=radius*(1-layer*.32)*(first?.57:1);
            int c=layer==0?0x68ff2908:layer==1?0xcaff8310:0xfffff4a6;
            tube(stack,out,u,v,start,neck,Math.min(r,first?.17:.21),r,c);
            if(length>nozzle)tube(stack,out,u,v,neck,end,r,r,c);
        }
        for(int i=0;i<(Buster.inferno(p)?44:14);i++){
            double z=(t*.74+i*3.19)%length,angle=i*2.4+t*.07;
            double span=radius*(first?.66:1.11)*Math.min(1,z/nozzle);
            if(z<1.3)continue;
            Vec3 spark=start.add(axis.scale(z)).add(u.scale(span*Math.cos(angle))).add(v.scale(span*Math.sin(angle)));
            square(stack,buffers,spark,0,0,first?.046f:.092f,(i&1)==0?0xffffeba3:0xffff6724);
        }
        for(double z=(t*1.25)%6;z<length;z+=6){
            double r=radius*Math.min(1,z/nozzle)*(first?.61:1.02);
            tube(stack,out,u,v,start.add(axis.scale(z)),start.add(axis.scale(z+.25)),r,r*1.04,0x92ffdb55);
        }
    }
    static void tube(PoseStack stack,VertexConsumer out,Vec3 u,Vec3 v,Vec3 from,Vec3 to,double r0,double r1,int color){
        Vec3 a=u;
        for(int i=1;i<=16;i++){
            double theta=i*Math.PI/8;
            Vec3 b=u.scale(Math.cos(theta)).add(v.scale(Math.sin(theta)));
            vertex(out,stack,from.add(a.scale(r0)),color);
            vertex(out,stack,from.add(b.scale(r0)),color);
            vertex(out,stack,to.add(b.scale(r1)),color);
            vertex(out,stack,to.add(a.scale(r1)),color);
            a=b;
        }
    }
    static void square(PoseStack stack,MultiBufferSource buffers,Vec3 origin,float x,float y,float r,int color){
        stack.pushPose();
        stack.translate(origin.x,origin.y,origin.z);
        stack.mulPose(MC.gameRenderer.getMainCamera().rotation());
        var v=buffers.getBuffer(RenderType.debugQuads());
        var mat=stack.last().pose();
        v.addVertex(mat,x-r,y-r,0).setColor(color);
        v.addVertex(mat,x+r,y-r,0).setColor(color);
        v.addVertex(mat,x+r,y+r,0).setColor(color);
        v.addVertex(mat,x-r,y+r,0).setColor(color);
        stack.popPose();
    }
    static void arc(PoseStack stack,MultiBufferSource buffers,Vec3 camera,float pt){
        var p=MC.player;
        var start=MC.level.getEntity(TwoWorlds.aimId) instanceof Player other && other.distanceTo(p)<=4?other:p;
        var pos=start.getPosition(pt).add(0,.1,0);
        Vec3 v=Motion.launch(p.getViewVector(pt),TwoWorlds.power);
        for(int i=0;i<65;i++){
            var to=pos.add(v);
            var hit=p.level().clip(new ClipContext(pos,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            boolean stop=hit.getType()!=HitResult.Type.MISS;
            Vec3 point=hit.getLocation().subtract(camera);
            if(point.length()>.65)square(stack,buffers,point,0,0,stop?.14f:.042f,stop?0xffffe0ff:0xffde70ff);
            if(stop)break;
            pos=to;
            v=v.add(0,-.08,0).multiply(i==0?.546:.91,.98,i==0?.546:.91);
        }
    }
    interface Pixel {void draw(float x,float y,float radius,int color);}
    static final String[] SHAPE={"01100110","11111111","11111111","01111110","00111100","00011000"};
    static void heart(float t,Pixel pixel){
        if(t<20 || t>145)return;
        float fade=envelope(t-20,125,10,14);
        float beat=(float)Math.pow(Math.max(0,Math.cos((t-30)*Math.PI/8)),6);
        float scale=fade*(1+.22f*beat);
        float burst=ease(t,80,94)*(1-ease(t,105,130));
        for(int j=0;j<6;j++)for(int i=0;i<8;i++){
            if(SHAPE[j].charAt(i)=='0')continue;
            float x=i-3.5f,y=j-2.5f;
            float a=(float)Math.atan2(y,x)+.24f*(i%3);
            float radius=burst*(6+(i*17+j*3)%7);
            boolean crack=t>68 && t<118 && i==3+j%2;
            pixel.draw(x*scale+radius*(float)Math.cos(a),y*scale+radius*(float)Math.sin(a),
                .51f*scale,crack?0xff63101e:0xffff1234);
        }
    }
    static void overlay(RenderGuiEvent.Post e){
        var p=MC.player;
        if(p==null)return;
        if(Motion.of(p)==Motion.ULT){
            var g=e.getGuiGraphics();float t=time(p),glow=envelope(t-28,20,6,14);
            g.fill(0,0,g.guiWidth(),g.guiHeight(),((int)(210*glow)<<24)|0xffffeb);
            if(MC.options.getCameraType().isFirstPerson()){
                int cx=g.guiWidth()/2,cy=g.guiHeight()/2+36-(int)(75*envelope(t,52,23,12));
                heart(49,(x,y,r,c)->g.fill(cx+Math.round((x-r)*4),cy+Math.round((y-r)*4),cx+Math.round((x+r)*4),cy+Math.round((y+r)*4),c));
            }
            return;
        }
        if(Motion.of(p)!=Motion.SOUL || !MC.options.getCameraType().isFirstPerson())return;
        var g=e.getGuiGraphics();
        float t=soulAge(p);
        int cx=g.guiWidth()/2,cy=g.guiHeight()/2;
        g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(110*envelope(t,160,24,26))<<24);
        heart(t,(x,y,r,c)->g.fill(cx+Math.round((x-r)*4),cy+Math.round((y-r)*4),
            cx+Math.round((x+r)*4),cy+Math.round((y+r)*4),c));
    }
}
