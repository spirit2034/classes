package dev.twoworlds;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class BusterRenderer extends EntityRenderer<Buster> {
    BusterRenderer(EntityRendererProvider.Context context){super(context);}
    public ResourceLocation getTextureLocation(Buster e){
        return ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    }
    // Cross-sections along a curved energy blade. The trailing copies narrow as they fade.
    public void render(Buster shot,float yaw,float pt,PoseStack pose,MultiBufferSource buffers,int light){
        var v=shot.getDeltaMovement();
        float t=shot.tickCount+pt;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(v.x,v.z)));
        pose.mulPose(Axis.XP.rotation((float)-Math.atan2(v.y,v.horizontalDistance())));
        pose.mulPose(Axis.ZP.rotationDegrees(-34+6*(float)Math.sin(t*.53)));
        float size=.68f+.32f*Choreo.ease(t,0,2);
        int mode=shot.style()%4;
        boolean ult=(shot.style()&4)!=0;
        if(shot.style()>=8)pose.mulPose(Axis.ZP.rotationDegrees(80));
        if(mode>=2){size*=.41f;pose.mulPose(Axis.ZP.rotationDegrees(t*26));}
        if(ult)size*=1.28f;
        pose.scale(size,size,size);
        var out=buffers.getBuffer(RenderType.debugQuads());
        for(int j=3;j>=0;j--){
            pose.pushPose();
            pose.translate(0,0,-j*.34);
            float scale=1-j*.13f;
            pose.scale(scale,scale,scale);
            var mat=pose.last().pose();
            if(mode!=0){
                int outer=mode==1?(ult?0xff110412:0xff5ecfed):mode==2?0xffff3509:0xff1fde79;
                int core=mode==1?(ult?0xffff1239:0xffffffff):mode==2?0xffffdc40:0xffd7ffca;
                blade(mat,out,.27f,outer,outer);
                blade(mat,out,.11f,core,core);
                if(mode>=2){pose.mulPose(Axis.ZP.rotationDegrees(90));blade(mat,out,.24f,outer,core);}
            }else if(j==0){
                blade(mat,out,.24f,0xff4b105d,0xffb11bb8);
                blade(mat,out,.17f,0xffff39b8,0xffff7bce);
                blade(mat,out,.085f,0xffffe5fc,0xffffffff);
            }else blade(mat,out,.12f,0x66e630af,0x55a022df);
            pose.popPose();
        }
        pose.popPose();
    }
    static void blade(Matrix4f mat,VertexConsumer out,float r,int dark,int bright){
        for(int i=-10;i<10;i++){
            float y=i*.1f, next=y+.1f;
            for(int face=0;face<4;face++){
                int c=face==0 || face==3?bright:dark;
                vertex(mat,out,y,r,face,c);
                vertex(mat,out,next,r,face,c);
                vertex(mat,out,next,r,face+1,c);
                vertex(mat,out,y,r,face+1,c);
            }
        }
    }
    static void vertex(Matrix4f mat,VertexConsumer out,float y,float radius,int face,int color){
        double a=face*Math.PI*.5;
        float thickness=radius*(1-y*y);
        float z=.28f-.85f*y*y+.35f*(.24f-radius);
        out.addVertex(mat,(float)Math.sin(a)*thickness+.55f*y*y-.2f+.42f*(.24f-radius),y,z+(float)Math.cos(a)*thickness*1.35f).setColor(color);
    }
}
