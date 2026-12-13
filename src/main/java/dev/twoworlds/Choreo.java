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
    // Arms are local to the shoulder line. Mirror the whole action for left-handed players.
    private static class Pose {
        float weight,lean,turn,step,bow,reach,across,roll,support,guard,spread;
        float x,y,z,pitch,bank,offY,offZ;
        Pose(float w){weight=w;}
    }
    static float soulAge(Player p){
        return time(p)*(Party.ultimate(p)?160f/24:160f/240);
    }
    // Pitch the skeleton and all attached render layers together around the hips.
    public static void root(Player p,PoseStack stack,float pt){
        if(!Bloom.on(p)||p.isPassenger()||p.isSwimming()||p.isFallFlying()||!p.isAlive())return;
        Pose a=sample(p);
        float bend=a.lean*a.weight;
        if(bend==0)return;
        stack.translate(0,.78,0);
        stack.mulPose(Axis.XP.rotation(-bend));
        stack.translate(0,-.78,0);
    }
    private static Pose sample(Player p){
        if(Bloom.on(p)){
            int i=Bloom.move(p);
            float t=Salon.age(p,Bloom.START)+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            if(p.isPassenger()||p.isSwimming()||p.isFallFlying()||!p.isAlive())return new Pose(0);
            if(Salon.age(p,Bloom.FLY)<Bloom.span(p)&&(i!=6||t>=Bloom.lengths[i])){
                float a=Salon.age(p,Bloom.FLY)+Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
                float beat=(float)Math.sin(.145*a);
                float glide=ease(p.walkAnimation.speed(1),.05f,.95f);
                Pose f=new Pose(envelope(a,Bloom.span(p),8,10));
                f.lean=.08f+.73f*glide;f.bow=-.8f*f.lean;
                f.reach=.15f+1.98f*glide;f.support=.16f-.52f*glide;
                f.roll=.92f-.74f*glide+.075f*beat;f.spread=.92f-.35f*glide+.075f*beat;
                f.step=.19f+.08f*beat;f.y=.04f*beat;f.offY=f.y;f.bank=5*beat;f.pitch=14*glide;
                if(i<6&&t<Bloom.lengths[i]){
                    float cast=envelope(t,Bloom.lengths[i],2,3);
                    f.reach+=(1.55f-f.reach)*cast;f.roll*=1-cast;
                }
                return f;
            }
            if(i==10&&Salon.age(p,Bloom.RUN)<70)return new Pose(0);
            if(t>=Bloom.lengths[i])return new Pose(0);
            boolean dash=i==6||i==7;

            float k=ease(t,i==6?5:2,i==6?8:5);
            Pose b=new Pose(envelope(t,Bloom.lengths[i],dash?2:4,dash?3:6));
            b.turn=.55f-1.05f*k;b.lean=dash?.12f+.65f*k:.22f*k;b.bow=-b.lean*.65f;
            b.reach=.56f+1.14f*k;b.support=1.3f-2*k;b.step=.59f-k*1.25f;
            b.across=-.55f+.64f*k;b.roll=.45f*(1-k);b.spread=.44f;
            if(i==0||i==8||i==9){
                b.turn=(float)Math.sin(t*.37)*.58f;b.reach=b.support=.35f+1.62f*k;
                b.roll=b.spread=1.4f-.68f*k;b.step=.28f;
            }else if(i==4){
                b.reach=1.58f+.56f*(float)Math.sin(t*1.1);b.support=3.2f-b.reach;
            }else if(i==3||i==5){b.support=b.reach=1.26f;b.spread=b.roll=.26f+.52f*k;}
            b.x=.19f*b.turn;b.y=.14f*b.reach;b.z=.22f-.52f*k;b.pitch=14*b.reach;b.bank=-46*b.turn;
            b.offY=.11f*b.support;b.offZ=-.11f*b.support;
            return b;
        }
        Motion clip=Motion.of(p);
        float t=time(p);
        int end=clip==Motion.BEAM?Buster.duration(p):clip.length;
        float w=envelope(t,end,3,5);
        Pose a=new Pose(w);
        switch(clip){
            case SLASH -> {
                // Cross the centre on the exact ticks on which each wave leaves the blade.
                boolean fast=Party.ultimate(p);
                float sweep=fast?(float)Math.cos(t*Math.PI/3)*-1:
                    1-2*ease(t,1,7)+2*ease(t,12,18);
                float high=fast?(float)Math.sin(t*Math.PI/3+.85):1-2*ease(t,2,8)+2*ease(t,9,13)-2*ease(t,14,20);
                float impact=1-Math.abs(sweep);
                a.weight=envelope(t,25,fast?1.5f:2.5f,fast?6:5);
                a.reach=1.48f+.61f*high;a.across=.96f*sweep-.12f;a.roll=.24f+.2f*high;
                a.turn=-.48f*sweep;a.lean=.1f+.15f*impact;a.step=.31f;a.support=.52f-.32f*sweep;
                a.spread=.44f;a.x=.32f*sweep-.16f;a.y=.10f+.13f*high;a.z=-.19f*impact;
                a.bank=48*sweep-12;a.pitch=-13*high;a.offY=-.24f;
            }
            case BUSTER -> {
                float wind=ease(t,0,15),hit=ease(t,16,23),follow=ease(t,25,35);
                float drive=envelope(t-16,17,5,11);
                a.weight=envelope(t,40,6,9);
                a.reach=.64f+2.15f*wind-2.31f*hit+.38f*follow;
                a.across=.54f*wind-1.34f*hit+.51f*follow;a.roll=.46f*wind-.34f*hit;
                a.turn=-.61f*wind+1.34f*hit-.53f*follow;a.lean=-.16f*wind+.61f*drive;
                a.support=.68f+.68f*wind-1.54f*hit;a.guard=.48f;a.step=.24f+.37f*drive;
                a.x=.12f*wind-.47f*hit+.24f*follow;a.y=.29f*wind-.53f*hit+.17f*follow;
                a.z=.13f*wind-.43f*drive;a.pitch=-29*wind+56*hit;a.bank=27*wind-67*hit;
                a.offY=.1f*wind-.28f*hit;
            }
            case BEAM -> {
                float ready=ease(t,0,Buster.charge(p)),kick=envelope(t-Buster.charge(p),11,2,9);
                float load=Buster.inferno(p)?1:.56f, pulse=(float)Math.sin(t*.64f)*.021f*load;
                a.weight=envelope(t,end,6,8);
                a.lean=.15f+load*(.19f*ready-.38f*kick+pulse);a.bow=.12f-.21f*ready;
                a.turn=-.19f;a.step=.29f+.32f*ready;
                a.reach=a.support=1.07f+.56f*ready+.12f*kick+pulse-p.getXRot()*.014f;
                a.across=-.38f+.2f*ready;a.guard=-a.across;a.roll=a.spread=.22f+.09f*kick;
                a.x=-.27f+.14f*ready;a.y=.09f+.05f*kick+pulse*.35f;
                a.z=.14f-.34f*ready+.17f*kick;a.bank=-19+11*ready;a.pitch=-15*kick;
                a.offY=a.y;a.offZ=a.z;
            }
            case DEFEND,PARRY -> {
                boolean quick=clip==Motion.PARRY;
                float brace=envelope(t-1,quick?6:10,2,quick?4:8);
                a.weight=envelope(t,end,quick?1:2,quick?4:5);
                a.lean=.21f+.13f*brace;a.bow=.16f;a.turn=.32f;a.step=.38f;
                a.reach=1.18f+.22f*brace;a.across=-.75f;a.roll=.26f;
                a.support=1.48f+.12f*brace;a.guard=.44f;
                a.x=-.24f;a.y=.15f+.04f*brace;a.z=-.13f+.08f*brace;a.bank=49;a.pitch=-9;
                a.offY=.17f;a.offZ=-.16f+.09f*brace;
            }
            case HEAL -> {
                float lift=ease(t,4,16),release=ease(t,16,27);
                a.weight=envelope(t,36,8,10);a.bow=.39f-.68f*lift+.31f*release;
                a.reach=a.support=1.04f+1.21f*lift-.73f*release;
                a.across=-.62f+.7f*lift;a.guard=-a.across;a.roll=a.spread=.11f+.58f*release;
                a.x=-.31f+.28f*release;a.y=a.offY=.04f+.22f*lift-.21f*release;
                a.z=a.offZ=.07f-.31f*release;a.bank=-24+46*release;
            }
            case CUT -> {
                float strike=ease(t,0,4),settle=ease(t,4,10);
                a.weight=envelope(t,10,1.4f,6);a.turn=-.24f+.55f*strike;
                a.reach=1.05f+.46f*strike;a.across=.44f-.83f*strike;a.roll=.17f;
                a.support=.32f;a.lean=.18f;a.step=.19f;a.x=.08f-.24f*strike;
                a.y=.13f-.17f*strike;a.z=-.29f*(strike-settle);a.bank=16-43*strike;
            }
            case SHIFT -> {
                float open=ease(t,4,14);a.weight=envelope(t,20,2,7);
                a.turn=.36f-.52f*open;a.bow=.36f-.48f*open;a.lean=.27f-.31f*open;
                a.reach=a.support=1.26f-.76f*open;a.across=-.72f+.95f*open;a.guard=-a.across;
                a.spread=a.roll=.58f*open;a.step=.28f;a.x=-.28f+.34f*open;
                a.y=a.offY=.12f-.23f*open;a.bank=-35+58*open;
            }
            case ULT -> {
                float rise=ease(t,6,28),returning=ease(t,38,53);
                float light=rise-returning;a.weight=envelope(t,60,9,9);
                a.bow=.44f-.98f*light;a.lean=.24f-.39f*light;a.step=.24f;
                a.reach=a.support=1.21f+.71f*light;a.across=-.64f+.94f*light;a.guard=-a.across;
                a.roll=a.spread=.82f*light;a.x=-.32f+.46f*light;
                a.y=a.offY=.03f+.12f*light;a.bank=-20+48*light;
            }
            case HOLD,THROW -> {
                boolean launch=clip==Motion.THROW;
                float extend=launch?ease(t,0,6):0;
                a.weight=launch?1-ease(t,10,24):envelope(t,400,7,5);
                a.lean=.31f-.52f*extend;a.step=.79f-.48f*extend;a.bow=.21f-.53f*extend;
                a.reach=1.05f+1.35f*extend;a.support=.78f+1.41f*extend;a.spread=a.roll=.47f;
                a.y=a.offY=.06f-.22f*extend;a.z=-.22f*extend;a.bank=23;
            }
            case CHECK -> {
                a.reach=1.46f;a.across=-.19f;a.support=.36f;a.bow=.17f;a.turn=.23f;
                a.z=-.2f;a.x=-.12f;a.y=.09f;a.bank=-11;
            }
            case DODGE -> {
                a.weight=envelope(t,10,2,5);a.lean=.46f;a.turn=-.49f;a.step=.72f;
                a.reach=-.47f;a.support=1.14f;a.spread=.29f;a.roll=.55f;
                a.x=.11f;a.y=a.offY=-.23f;a.bank=32;
            }
            case FALL,SOUL -> {
                a.weight=clip==Motion.FALL?ease(t,0,14):1-ease(soulAge(p),134,160);
                a.lean=.58f;a.step=1.12f;a.bow=.88f;a.reach=.73f;a.support=.21f;
                a.y=a.offY=-.84f;a.bank=-27;
            }
            default -> a.weight=0;
        }
        return a;
    }
    public static void hand(Player p,InteractionHand hand,PoseStack pose,float swing){
        if(Salon.on(p)){TideView.hand(p,hand,pose);return;}
        if(!Bloom.on(p)&&Motion.of(p)==Motion.IDLE)return;
        Pose a=sample(p);
        boolean main=hand==InteractionHand.MAIN_HAND;
        int side=(p.getMainArm()==HumanoidArm.RIGHT)==main?1:-1;
        float w=a.weight;
        // Rotate around the grip rather than the camera origin.
        pose.translate(side*(.56+(main?a.x:a.x*.55)*w),-.52+(main?a.y:a.offY)*w,-.72+(main?a.z:a.offZ)*w);
        pose.mulPose(Axis.ZP.rotationDegrees(side*(main?a.bank:a.bank*.36f)*w));
        pose.mulPose(Axis.XP.rotationDegrees(a.pitch*w));
        pose.translate(-side*.56,.52,.72);
    }
    public static void body(Player p,PlayerModel<?> m){
        if(Salon.on(p)){TideView.body(p,m);return;}
        if(!Bloom.on(p)&&Motion.of(p)==Motion.IDLE)return;
        Pose a=sample(p);float w=a.weight;
        var arm=p.getMainArm()==HumanoidArm.RIGHT?m.rightArm:m.leftArm;
        var off=arm==m.rightArm?m.leftArm:m.rightArm;
        int s=arm==m.rightArm?1:-1;
        m.body.yRot+=(s*a.turn-m.body.yRot)*w;
        if(!Bloom.on(p))m.body.xRot+=a.lean*w;
        m.head.xRot+=a.bow*w;
        float turn=m.body.yRot;
        // Keep both shoulders attached when the hips turn. Preserve vanilla crouching offsets.
        float depth=(float)Math.sin(turn)*5,wide=(float)Math.cos(turn)*5;
        m.rightArm.x+=(-wide-m.rightArm.x)*w;m.leftArm.x+=(wide-m.leftArm.x)*w;
        m.rightArm.z+=(depth-m.rightArm.z)*w;m.leftArm.z+=(-depth-m.leftArm.z)*w;
        arm.xRot+=(-a.reach-arm.xRot)*w;arm.yRot+=(s*a.across-arm.yRot)*w;
        arm.zRot+=(s*a.roll-arm.zRot)*w;
        off.xRot+=(-a.support-off.xRot)*w;off.yRot+=(s*a.guard-off.yRot)*w;
        off.zRot+=(-s*a.spread-off.zRot)*w;
        if(Bloom.on(p)){
            m.leftLeg.xRot+=(-s*a.step-m.leftLeg.xRot)*w;
            m.rightLeg.xRot+=(s*a.step-m.rightLeg.xRot)*w;
        }else{m.leftLeg.xRot-=s*a.step*w;m.rightLeg.xRot+=s*a.step*w;}
        layers(m);
    }
    static void layers(PlayerModel<?> m){
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
    }
}
