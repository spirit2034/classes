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
    static final ResourceLocation RALSEI=ResourceLocation.fromNamespaceAndPath("twoworlds","textures/ralsei.png");
    static PlayerModel<AbstractClientPlayer> wide,slim;
    static final java.util.Map<Player,Vec3> anchors=new java.util.WeakHashMap<>();
    static void register(){
        NeoForge.EVENT_BUS.addListener(Stage::level);
        NeoForge.EVENT_BUS.addListener(Stage::overlay);
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Pre e)->{
            if(Motion.of(e.getEntity())==Motion.SOUL)e.setCanceled(true);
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
            if(clip!=Motion.BUSTER && clip!=Motion.THROW && clip!=Motion.HEAL && clip!=Motion.SOUL)continue;
            boolean soul=clip==Motion.SOUL;
            if(soul && !Forms.enabled(p))continue;
            if(soul && p==MC.player && MC.options.getCameraType().isFirstPerson())continue;
            boolean heal=clip==Motion.HEAL;
            float t=time(p), w=soul?envelope(t,160,19,25):envelope(t,clip.length,6,7);
            Vec3 location=p.getPosition(pt);
            if(clip==Motion.THROW){
                if(MC.level.getEntity((int)p.getAttributeValue(Forms.TARGET)) instanceof Player ally)location=ally.getPosition(pt);
                if(t<12 || !anchors.containsKey(p))anchors.put(p,location);
                location=anchors.get(p);
            }
            Vec3 origin=location.subtract(camera);
            float yaw=p.getViewYRot(pt);
            Vec3 forward=Vec3.directionFromRotation(0,yaw);
            Vec3 offset=soul?Vec3.ZERO:clip==Motion.THROW?forward.scale(-.58).add(forward.cross(new Vec3(0,1,0)).scale(.48)):
                forward.scale(p==MC.player && MC.options.getCameraType().isFirstPerson()?1.68:.65).add(forward.cross(new Vec3(0,1,0)).scale(heal?-.98:.98));
            stack.pushPose();
            stack.translate(origin.x+offset.x,origin.y,origin.z+offset.z);
            stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
            if(wide==null){
                wide=new PlayerModel<>(MC.getEntityModels().bakeLayer(ModelLayers.PLAYER),false);
                slim=new PlayerModel<>(MC.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM),true);
            }
            var m=heal?slim:wide;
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
            }else if(heal){
                float cast=envelope(t,32,16,11);
                m.head.xRot=.36f*w-.52f*cast;
                m.rightArm.xRot=m.leftArm.xRot=-1.96f*cast;
                m.rightArm.zRot=.61f*cast;m.leftArm.zRot=-.61f*cast;
                drop=-.095f*cast;
            }else if(clip==Motion.THROW){
                float crouch=envelope(t,14,9,5), lift=envelope(t-8,15,5,8);
                drop=.29f*crouch;
                m.body.xRot=.4f*crouch;m.head.xRot=.16f*crouch-.64f*lift;
                m.rightLeg.xRot=-.94f*crouch;m.leftLeg.xRot=.78f*crouch;
                m.rightArm.xRot=m.leftArm.xRot=-1.1f*w-1.62f*lift+.31f*crouch;
                m.rightArm.zRot=.26f*w;m.leftArm.zRot=-.26f*w;
            }else{
                float lift=ease(t,3,14), strike=ease(t,16,21),release=ease(t,25,40);
                m.rightArm.xRot=-.55f*w-2.37f*lift+2.14f*strike+.23f*release;
                m.rightArm.zRot=.29f*w;m.rightArm.yRot=-.81f*strike*(1-release);
                m.leftArm.xRot=-.8f*lift+.8f*strike;
                m.body.yRot=.44f*lift-.94f*strike+.5f*release;
                m.rightLeg.xRot=.39f*w;m.leftLeg.xRot=-.39f*w;
                drop=.17f*envelope(t-15,22,6,14);
                m.head.xRot=-.24f*lift+.55f*strike-.31f*release;
                stack.translate(0,0,.12f*lift-.45f*strike+.33f*release);
                stack.mulPose(Axis.YP.rotationDegrees(-23*lift+56*strike-33*release));
            }
            layers(m);
            float size=soul?.9375f:heal?.86f:1.06f;
            stack.translate(0,1.501*size-drop,0);
            stack.scale(-size,-size,size);
            var tex=soul?TwoWorlds.skin(p):heal?RALSEI:SUSIE;
            int alpha=Math.clamp(Math.round(soul?255-162*w:227*w),0,255);
            m.renderToBuffer(stack,buffers.getBuffer(RenderType.entityTranslucent(tex)),0xf000f0,OverlayTexture.NO_OVERLAY,(alpha<<24)|0xffffff);
            if(clip==Motion.BUSTER && w>.35){
                m.translateToHand(HumanoidArm.RIGHT,stack);
                stack.mulPose(Axis.XP.rotationDegrees(-90));
                stack.mulPose(Axis.YP.rotationDegrees(180));
                stack.translate(.0625,.125,-.625);
                stack.scale(w,w,w);
                MC.getItemRenderer().renderStatic(new ItemStack(Items.IRON_AXE),ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    0xf000f0,OverlayTexture.NO_OVERLAY,stack,buffers,MC.level,0);
            }
            stack.popPose();
            if(soul)heart(t,(x,y,r,color)->square(stack,buffers,origin.add(0,1.52,0),x*.034f,-y*.034f,r*.034f,color));
        }
        if(TwoWorlds.aiming && !TwoWorlds.cancelled)arc(stack,buffers,camera,pt);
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
        Vec3 v=Motion.launch(p.getViewVector(pt));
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
        if(p==null || Motion.of(p)!=Motion.SOUL || !MC.options.getCameraType().isFirstPerson())return;
        var g=e.getGuiGraphics();
        float t=time(p);
        int cx=g.guiWidth()/2,cy=g.guiHeight()/2;
        g.fill(0,0,g.guiWidth(),g.guiHeight(),(int)(110*envelope(t,160,24,26))<<24);
        heart(t,(x,y,r,c)->g.fill(cx+Math.round((x-r)*4),cy+Math.round((y-r)*4),
            cx+Math.round((x+r)*4),cy+Math.round((y+r)*4),c));
    }
}
