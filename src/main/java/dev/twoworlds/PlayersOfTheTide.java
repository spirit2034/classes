package dev.twoworlds;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static dev.twoworlds.Salon.*;
import static dev.twoworlds.Choreo.ease;
import static dev.twoworlds.Choreo.envelope;

// Shapes are built from rings in local space. Keep the animated parts separate so
// the tips can trail the root of each arm, tail, fan or veil.
final class PlayersOfTheTide {
    static final int DEEP=0x13295a,INK=0x0a1237,SEA=0x245ed2,SKY=0x36bafa,ICE=0x80f4ff,
        PEARL=0xeaffff,GOLD=0xffc56b,IVORY=0xfff2bd,VIOLET=0x6951d2,ROSE=0xfb9ace;
    static final double TAU=2*PI;
    final PoseStack pose;
    final VertexConsumer out;
    final int sides;
    final double t;
    PlayersOfTheTide(PoseStack pose,MultiBufferSource buffers,double t,boolean near){
        this.pose=pose;this.out=buffers.getBuffer(RenderType.debugQuads());this.t=t;
        sides=near?12:6;
    }
    void push(double x,double y,double z){
        pose.pushPose();pose.translate(x,y,z);
    }
    void pop(){pose.popPose();}
    void turn(double a){pose.mulPose(Axis.YP.rotation((float)a));}
    void roll(double a){pose.mulPose(Axis.ZP.rotation((float)a));}
    void pitch(double a){pose.mulPose(Axis.XP.rotation((float)a));}
    static int tint(int c,double k){
        return 0xff000000 | (int)min(255,((c>>16)&255)*k)<<16 | (int)min(255,((c>>8)&255)*k)<<8 | (int)min(255,(c&255)*k);
    }
    void v(double x,double y,double z,int c){
        out.addVertex(pose.last().pose(),(float)x,(float)y,(float)z).setColor(c);
    }
    void ring(double y,double r,double yy,double rr,int base,int top,int n){
        for(int j=0;j<n;j++){
            double a=TAU*j/n,b=TAU*(j+1)/n;
            double k=.86+.18*cos(a-1.9)+.13*pow(max(0,cos(a+.17)),9);
            int low=tint(base,k),high=tint(top,k);
            v(cos(a)*r,y,sin(a)*r,low);v(cos(a)*rr,yy,sin(a)*rr,high);
            v(cos(b)*rr,yy,sin(b)*rr,high);v(cos(b)*r,y,sin(b)*r,low);
        }
    }
    void orb(double x,double y,double z,double w,double h,double d,int color){
        push(x,y,z);pose.scale((float)w,(float)h,(float)d);
        int n=w>.115?sides:min(sides,8);
        ring(-1,0,-.48,.88,tint(color,.58),tint(color,.81),n);
        ring(-.48,.88,.15,1,tint(color,.81),color,n);
        ring(.15,1,.7,.72,color,tint(color,1.18),n);
        ring(.7,.72,1,0,tint(color,1.18),tint(color,1.36),n);
        pop();
    }
    void bead(double x,double y,double z,double r,int c){orb(x,y,z,r,r,r,c);}
    void rod(Vec3 a,Vec3 b,double start,double end,int c,int d){
        Vec3 delta=b.subtract(a);
        push(a.x,a.y,a.z);turn(atan2(delta.x,delta.z));pitch(atan2(delta.horizontalDistance(),delta.y));
        ring(0,start,delta.length(),end,c,d,6);pop();
    }
    void eyes(double x,double y,double z,double scale){
        for(int side:new int[]{-1,1}){
            push(side*x,y,z);turn(side*.24);
            double blink=1-.92*pow(max(0,cos(t*.067)),260);
            pose.scale((float)scale,(float)(scale*blink),(float)scale);
            orb(0,0,0,.061,.092,.034,INK);
            orb(0,-.021,.027,.038,.047,.014,SKY);
            bead(-.016,.035,.029,.022,PEARL);
            pop();
        }
    }
    void jewel(double x,double y,double z,double r){
        push(x,y,z);pose.scale((float)r,(float)(r*1.45),(float)(r*.6));
        ring(-1,0,0,1,DEEP,SKY,6);ring(0,1,1,0,SKY,ICE,6);
        pop();
    }
    void conductor(double k){
        for(int i=0;i<8;i++){
            double a=i*PI/4;
            push(0,-.07,0);turn(a);
            Vec3 old=new Vec3(.125,0,0);
            for(int j=1;j<=8;j++){
                double u=j/8.,wave=t*.105+i*1.6-u*3.2;
                Vec3 next=new Vec3(.125+.31*u+.056*sin(wave)*u,-.33*sin(u*2.35)+.065*cos(wave)*u+.18*k*u,.068*sin(wave)*u);
                rod(old,next,.078-.008*(j-1),.078-.008*j,j<5?SEA:SKY,j<5?SKY:ICE);
                if(j==4||j==6)bead(next.x,next.y-.028,next.z,.022,PEARL);
                old=next;
            }
            bead(old.x,old.y,old.z,.021,GOLD);pop();
        }
        orb(0,.09,0,.336,.355,.31,SEA);
        orb(0,.034,.11,.294,.23,.226,SKY);
        eyes(.129,.052,.312,1.05);
        ring(-.145,.282,-.105,.31,GOLD,IVORY,16);
        for(int s:new int[]{-1,1}){
            push(s*.1,-.14,.29);roll(s*.41);orb(0,0,0,.104,.064,.044,DEEP);pop();
            bead(s*.296,.11,.072,.067,GOLD);jewel(s*.32,.011,.08,.04);
        }
        bead(0,-.139,.33,.044,IVORY);
        // Split plume, pearl band and pendant.
        push(0,.29,0);roll(.14);
        orb(0,.08,0,.32,.169,.29,DEEP);
        ring(.017,.326,.052,.328,GOLD,IVORY,16);
        ring(.056,.326,.102,.31,SEA,VIOLET,16);
        for(int j=0;j<10;j++)bead(.318*cos(j*TAU/10),.08,.318*sin(j*TAU/10),.018,ICE);
        jewel(0,.114,.32,.069);
        for(int j=0;j<3;j++){
            push(-.07,.181,0);roll(.39+.39*j+.11*sin(t*.13));orb(0,.134,0,.052,.16-j*.017,.032,j==1?ICE:SKY);pop();
        }
        pop();
    }
    void cheval(double k){
        Vec3 prev=new Vec3(0,-.06,0);
        for(int i=1;i<=20;i++){
            double a=i*.281,r=.291-i*.011;
            Vec3 next=new Vec3(0,-.33+r*cos(a),-r*sin(a)+.062*sin(t*.12-i*.22));
            rod(prev,next,.102-i*.004,.098-i*.004,i%4==0?GOLD:SEA,SKY);prev=next;
        }
        bead(prev.x,prev.y,prev.z,.03,ICE);
        orb(0,.045,.008,.175,.262,.208,SEA);
        orb(0,.046,.11,.126,.207,.137,ICE);
        for(int j=0;j<3;j++)orb(0,-.052+.076*j,.233,.079,.012,.014,GOLD);
        for(int s:new int[]{-1,1}){
            push(.118*s,.14,.02);turn(s*(.42+.19*sin(t*.54)));
            for(int i=0;i<4;i++){
                push(0,0,0);roll(-s*(.53+i*.35));
                orb(0,.133,0,.042,.20-i*.022,.024,i%2==0?SKY:ICE);
                bead(0,.331-i*.022,0,.016,GOLD);pop();
            }
            pop();
        }
        push(0,.16,0);pitch(.13*sin(t*.123)-.34*k);
        orb(0,.12,-.04,.147,.209,.148,SEA);
        for(int j=0;j<4;j++){
            push(0,.18+j*.074,-.132);pitch(-.93+.16*j);
            orb(0,.1,0,.03,.136,.049,j%2==0?VIOLET:SKY);pop();
        }
        orb(0,.275,.056,.207,.195,.211,SKY);
        eyes(.122,.292,.211,.77);
        rod(new Vec3(0,.235,.19),new Vec3(0,.184,.392),.088,.056,SKY,ICE);
        orb(0,.184,.39,.074,.069,.024,GOLD);orb(0,.186,.408,.045,.041,.014,DEEP);
        ring(.394,.172,.424,.179,GOLD,IVORY,12);
        for(int i=0;i<6;i++){
            double a=i*PI/3;
            rod(new Vec3(.155*cos(a),.418,.155*sin(a)),new Vec3(.19*cos(a),.53,.19*sin(a)),.046,0,GOLD,IVORY);
        }
        jewel(0,.451,.18,.045);pop();
    }
    void duchess(double k){
        for(int s:new int[]{-1,1}){
            for(int i=0;i<4;i++){
                double z=.12-i*.115,wiggle=.048*sin(t*.19+i*1.7+s);
                Vec3 knee=new Vec3(s*(.46+.071*sin(i)),.014+wiggle,z*1.5);
                rod(new Vec3(.22*s,-.076,z),knee,.06,.042,DEEP,SEA);
                bead(knee.x,knee.y,knee.z,.044,GOLD);
                rod(knee,new Vec3(knee.x+s*.09,-.217+wiggle,z*2),.044,.009,SKY,ICE);
            }
            push(s*.26,0,.14);roll(s*(.29+.75*k+.066*sin(t*.16+s)));
            rod(Vec3.ZERO,new Vec3(.28*s,.03,.19),.062,.091,SEA,SKY);
            push(.28*s,.03,.19);turn(-s*.38);
            orb(0,0,0,.157,.14,.135,SEA);
            for(int j:new int[]{1,-1}){
                push(0,j*.05,.04);pitch(-j*(.29+.6*k));
                orb(0,0,.116,.099,.069,.183,j==1?SKY:ICE);
                bead(0,0,.27,.032,GOLD);pop();
            }
            pop();pop();
        }
        orb(0,-.011,0,.408,.222,.331,SEA);
        orb(0,-.051,.19,.299,.167,.171,SKY);eyes(.127,-.019,.34,.9);
        push(0,.098,0);pose.scale(1,.91f,.85f);
        ring(0,.391,.032,.401,GOLD,IVORY,18);ring(.032,.4,.151,.23,DEEP,VIOLET,18);
        ring(.151,.23,.18,0,VIOLET,SKY,18);pop();
        for(int i=-3;i<=3;i++){
            push(0,.175,-.095);roll(i*.339);
            double h=.181-abs(i)*.018;
            orb(0,h,0,.076,h,.041,i%2==0?VIOLET:SEA);
            bead(0,2*h,0,.031,i%2==0?PEARL:GOLD);pop();
        }
        orb(0,.227,.053,.161,.135,.129,PEARL);
        jewel(0,.146,.32,.064);
    }
    void cantor(double k){
        double pulse=.047*sin(t*.12)+.065*k;
        for(int i=0;i<9;i++){
            push(0,0,0);turn(i*TAU/9);Vec3 old=new Vec3(.19,0,0);
            for(int j=1;j<=12;j++){
                double u=j/12.,a=t*.106-i-u*4;
                Vec3 next=new Vec3(.19+u*(.083+.076*sin(a)+pulse),-u*(.61+.12*sin(i*4)),.087*u*cos(a));
                rod(old,next,.049-.003*j,.046-.003*j,j<6?SKY:ICE,j<6?ICE:PEARL);old=next;
            }
            bead(old.x,old.y,old.z,.024,i%2==0?GOLD:ICE);pop();
        }
        orb(0,.016,0,.248,.283,.24,ICE);eyes(.104,-.01,.218,.87);
        ring(.107,.42+pulse,.209,.345+pulse,SKY,ICE,20);
        ring(.209,.345+pulse,.35,.215,ICE,PEARL,20);ring(.35,.215,.41,0,PEARL,IVORY,20);
        for(int i=0;i<12;i++){
            push(0,.113,0);turn(i*TAU/12);
            orb(0,0,.369+pulse,.107,.068,.066,i%2==0?PEARL:SKY);
            bead(0,0,.428+pulse,.022,GOLD);pop();
        }
        push(0,.538,0);pitch(.22);ring(0,.29,.029,.291,GOLD,IVORY,22);pop();
        jewel(0,.513,0,.088);jewel(0,-.241,.213,.055);
    }
    static void render(Player p,PoseStack stack,MultiBufferSource buffers,Vec3 camera,float pt,boolean first){
        if(!p.isAlive()||p.isSpectator())return;
        double clock=now(p)%24000+pt;
        var m=new PlayersOfTheTide(stack,buffers,clock,p.position().distanceToSqr(camera)<225);
        float age=Salon.age(p,CAST)+pt,change=Salon.age(p,CHANGE)+pt,show=Salon.age(p,SHOW)+pt;
        Vec3 center=p.getPosition(pt).subtract(camera);
        if(show<360||change<16||age<20)m.stage(center,show,change,age,light(p));
        if(!first){
            // The same cloth skin carries two different badges: crescent or sun.
            m.push(center.x,center.y+2.23+.045*sin(clock*.11),center.z);
            m.turn(-toRadians(p.getViewYRot(pt)));
            double spin=.1*sin(clock*.083);
            m.roll(spin);
            if(light(p)){
                for(int i=0;i<8;i++){
                    m.push(0,0,0);m.roll(i*PI/4);m.jewel(0,.118,0,i%2==0?.05:.027);m.pop();
                }
                m.bead(0,0,0,.062,IVORY);
            }else{
                Vec3 old=new Vec3(-.171,.098,0);
                for(int j=1;j<=16;j++){
                    double a=PI*(1-j/16.);
                    Vec3 next=new Vec3(.171*cos(a),.098-.19*sin(a),0);
                    m.rod(old,next,.006+.032*sin((j-1)*PI/16),.006+.032*sin(j*PI/16),SEA,ICE);
                    old=next;
                }
                m.jewel(0,.055,0,.051);
            }
            m.pop();
        }
        if(age>=600)return;
        var target=p.level().getEntity((int)val(p,Forms.TARGET));
        for(int id=light(p)?3:0;id<(light(p)?4:3);id++){
            double size=envelope(age,600,11,14)*ease(change,0,8);
            if(size<.01)continue;
            Vec3 at=anchor(p,id,pt).subtract(camera);
            Vec3 facing=Vec3.directionFromRotation(0,p.getViewYRot(pt));
            if(first){
                // Keep the three silhouettes on the margins of the view, away from the reticle.
                double offset=id==1?1.93:id==3?1.74:id==2?-1.87:-1.58;
                double y=id==0?.48:id==2?-.32:-.07;
                Vec3 right=Vec3.directionFromRotation(0,p.getViewYRot(pt)+90);
                Vec3 view=p.getViewVector(pt),up=right.cross(view);
                at=view.scale(2.17).add(right.scale(offset)).add(up.scale(y+.076*sin(clock*.11+id)));
                var block=p.level().clip(new net.minecraft.world.level.ClipContext(camera,camera.add(at),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                if(block.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
                size*=.59;
                facing=at.scale(-1);
            }
            float hit=0;
            if(id<3&&target!=null&&target.isAlive()){
                Vec3 end=target.getPosition(pt).subtract(camera).add(0,target.getBbHeight()*.55,0);
                facing=end.subtract(at);
                float phase=age%PERIOD[id]-IMPACT[id];
                hit=envelope(phase+9,15,6,8);
                if(phase>=-6&&phase<=0){
                    double f=(6+phase)/6;
                    for(int j=0;j<5;j++){
                        double h=max(0,f-j*.047);
                        Vec3 a=at.lerp(end,h).add(0,(id==2?1.7:.5)*sin(h*PI),0);
                        m.push(a.x,a.y,a.z);m.bead(0,0,0,(id==2?.18:.1)*(1-j*.15),j==0?PEARL:SKY);m.pop();
                    }
                }
                at=at.add(facing.normalize().scale(.19*hit));
            }else if(id==3)hit=envelope((age%40)+1,30,15,14);
            if(first&&at.length()<.65)continue;
            m.push(at.x,at.y-.39*(1-size),at.z);m.turn(atan2(facing.x,facing.z)+.31*sin(clock*.062+id)+2.2*(1-size));
            m.pitch(.065*sin(clock*.09+id)-.23*hit);
            stack.scale((float)size,(float)size,(float)size);
            switch(id){case 0->m.conductor(hit);case 1->m.cheval(hit);case 2->m.duchess(hit);default->m.cantor(hit);}
            m.pop();
        }
    }
    void stage(Vec3 center,float show,float change,float cast,boolean light){
        int color=light?ICE:SKY;
        boolean burst=show<360;
        double u=burst?envelope(show,360,15,18):envelope(min(change,cast),20,6,12);
        if(u<=0)return;
        push(center.x,center.y+.035,center.z);
        double radius=(burst?3.4:1.1)*u;
        ring(0,radius,.009,radius+.035,GOLD,IVORY,64);
        ring(.01,radius*.92,.014,radius*.94,SEA,color,64);
        if(burst){
            double peak=envelope(show,43,12,26);
            for(int i=0;i<12;i++){
                double a=i*PI/6+t*.009;
                double height=(i%2==0?1.9:1.32)*peak+.17;
                Vec3 prior=new Vec3(cos(a)*radius,.012,sin(a)*radius);
                for(int j=1;j<=8;j++){
                    double h=j/8.,r=radius*(1-.21*h);
                    Vec3 next=new Vec3(cos(a+.14*h)*r,height*sin(h*PI),sin(a+.14*h)*r);
                    rod(prior,next,.022*u,.018*u,j<4?SEA:SKY,j<=4?ICE:SKY);
                    if((i+j)%3==0)bead(next.x,next.y+.06*sin(j+t*.19),next.z,.039*peak,PEARL);
                    prior=next;
                }
            }
        }
        for(int j=0;j<(burst?24:12);j++){
            double a=TAU*j/(burst?24:12)+t*.012;
            double h=(t*.025+j*.381)%1;
            if(burst&&j%3==0){
                push(radius*cos(a),.012,radius*sin(a));turn(-a);roll(PI/2);
                jewel(0,0,0,.089);pop();
            }
            bead(radius*cos(a),h*u*1.75,radius*sin(a),.033*sin(PI*h),j%2==0?PEARL:color);
        }
        pop();
    }
}
