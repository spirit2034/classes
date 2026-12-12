package dev.twoworlds;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;

public final class Choreo {
    static float time(Player p){
        return Motion.age(p)+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }
    static float ease(float t,float a,float b){
        float u=Math.clamp((t-a)/(b-a),0f,1f);
        return u*u*(3-2*u);
    }
    static float envelope(float t,float end,float in,float out){
        return ease(t,0,in)*(1-ease(t,end-out,end));
    }
    static float slash(float t){
        return .72f*ease(t,0,4)-1.72f*ease(t,4,8)+.32f*ease(t,9,14)+1.68f*ease(t,15,19)-ease(t,19,25);
    }
    public static void hand(Player p,InteractionHand hand,PoseStack pose,float swing){
        Motion clip=Motion.of(p);
        float t=time(p);
        int side=(p.getMainArm()==HumanoidArm.RIGHT)==(hand==InteractionHand.MAIN_HAND)?1:-1;
        boolean main=hand==InteractionHand.MAIN_HAND;
        float w=envelope(t,clip.length,3,4);
        switch(clip){
            case SLASH -> {
                float cut=slash(t);
                if(main){
                    pose.translate(side*(.34*cut-.18*w),.22*w+.19*cut*(t<11?1:-1),-.16*w);
                    pose.mulPose(Axis.ZP.rotationDegrees(side*(-50*cut+10*w)));
                    pose.mulPose(Axis.XP.rotationDegrees(-18*w));
                }else pose.translate(0,-.26*w,0);
            }
            case DEFEND -> {
                float raise=envelope(t,30,5,6);
                float brace=envelope(t-3,9,2,7);
                // Rotate around the hand, not the camera.
                pose.translate(side*(.56-(main?.24:.10)*raise),-.52+(main?.16:.18)*raise-.05*brace,-.72-.08*raise+.05*brace);
                pose.mulPose(Axis.ZP.rotationDegrees(side*(main?56:8)*raise));
                pose.mulPose(Axis.YP.rotationDegrees(side*(main?-15:24)*raise));
                pose.mulPose(Axis.XP.rotationDegrees(-9*raise+6*brace));
                pose.translate(-side*.56,.52,.72);
            }
            case PARRY,SHIFT -> {
                pose.translate(-side*.2*w,.14*w,-.08*w);
                pose.mulPose(Axis.ZP.rotationDegrees(side*18*w));
            }
            case HEAL,CHECK,THROW,BUSTER -> {
                pose.translate(-side*.1*w,main?.09*w:-.12*w,-.14*w);
                pose.mulPose(Axis.XP.rotationDegrees(-12*w));
            }
            case DODGE,SOUL -> pose.translate(0,-.75*w,0);
            default -> {
                if(main && Forms.dark(p) && swing>0 && p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS))
                    pose.mulPose(Axis.ZP.rotationDegrees(side*18*(float)Math.sin(Math.PI*2*swing)));
            }
        }
    }
    public static void body(Player p,PlayerModel<?> m){
        Motion clip=Motion.of(p);
        float t=time(p), w=envelope(t,clip.length,4,5);
        var arm=p.getMainArm()==HumanoidArm.RIGHT?m.rightArm:m.leftArm;
        int side=arm==m.rightArm?1:-1;
        switch(clip){
            case DEFEND -> {
                var shield=side==1?m.leftArm:m.rightArm;
                float hold=envelope(t,30,5,6);
                float brace=envelope(t-3,10,2,8);
                float lean=.2f*hold+.1f*brace;
                m.head.xRot+=lean*.73f;
                m.body.xRot+=lean;
                m.body.yRot+=side*.38f*hold;
                m.head.y+=1.6f*hold;m.body.y+=1.6f*hold;
                shield.y+=1.6f*hold;arm.y+=1.6f*hold;
                shield.xRot+=(-1.48f-shield.xRot)*hold+.1f*brace;
                shield.yRot=shield.yRot*(1-hold)+.43f*side*hold;
                arm.xRot+=(-1.13f-arm.xRot)*hold;
                arm.yRot+=(-side*.85f-arm.yRot)*hold;
                arm.zRot+=side*.39f*hold;
                m.leftLeg.xRot-=side*.48f*hold;
                m.rightLeg.xRot+=side*.48f*hold;
            }
            case SHIFT,PARRY -> {
                m.head.xRot+=.24f*w;
                m.rightArm.xRot+=(-1.32f-m.rightArm.xRot)*w;
                m.leftArm.xRot+=(-1.32f-m.leftArm.xRot)*w;
                m.rightArm.yRot+=(-.62f-m.rightArm.yRot)*w;
                m.leftArm.yRot+=(.62f-m.leftArm.yRot)*w;
            }
            case CUT -> {
                float cut=(ease(t,0,2)-2*ease(t,2,6)+ease(t,6,10))*side;
                m.body.yRot-=cut*.29f;
                arm.yRot+=cut*.45f;
                arm.zRot+=side*w*.28f;
            }
            case SLASH -> {
                float a=slash(t)*side;
                arm.xRot+=(-1.57f-arm.xRot)*w-.68f*a*(t<11?1:-1);
                arm.yRot+=a*1.15f;
                arm.zRot+=side*.26f*w;
                m.body.yRot-=a*.47f;
                m.leftLeg.xRot+=.22f*a;
                m.rightLeg.xRot-=.22f*a;
            }
            case HEAL,CHECK,THROW,BUSTER -> arm.xRot+=(-1.48f-arm.xRot)*w;
            case DODGE -> {m.body.xRot+=w*.55f;m.head.xRot+=w*.22f;m.rightLeg.xRot-=w*.6f;}
            default -> {return;}
        }
        layers(m);
    }
    static void layers(PlayerModel<?> m){
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }
}
