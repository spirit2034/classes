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
    void jewel(double x,double y,double z,double r){
        push(x,y,z);pose.scale((float)r,(float)(r*1.45),(float)(r*.6));
        ring(-1,0,0,1,DEEP,SKY,6);ring(0,1,1,0,SKY,ICE,6);
        pop();
    }
    static final int ABYSS=0x041731, NAVY=0x062955, LAPIS=0x09518a, BLUE=0x167fbd,
        FOAM=0x99eff8, AZURE=0x52bde1, GLASS=0x69d7ed, MINT=0xa3ffdd;

    static int mix(int a,int b,double f){
        double k=max(0,min(1,f));
        int r=(int)((a>>16&255)*(1-k)+(b>>16&255)*k);
        int g=(int)((a>>8&255)*(1-k)+(b>>8&255)*k);
        return r<<16|g<<8|(int)((a&255)*(1-k)+(b&255)*k);
    }
    // Each cross section describes its centre, two radii and material. The oval
    // follows the tangent, so a twisting current can turn back on itself.
    record Section(double x,double y,double z,double width,double depth,int color){
        Vec3 at(){return new Vec3(x,y,z);}
    }
    @FunctionalInterface interface Path {Section at(double u);}
    void sweep(int count,Path path){
        int n=sides==6?5:8;
        Vec3[] last=new Vec3[n],next=new Vec3[n];
        Section prev=path.at(0),curr=prev;
        Vec3 normal=new Vec3(0,0,1);
        for(int i=0;i<=count;i++){
            Section after=i==count?curr:path.at((i+1.)/count);
            Vec3 tangent=after.at().subtract(prev.at()).normalize();
            if(abs(tangent.dot(normal))>.995)normal=new Vec3(0,1,0);
            Vec3 across=tangent.cross(normal).normalize();
            normal=across.cross(tangent).normalize();
            for(int j=0;j<n;j++){
                double a=j*TAU/n;
                next[j]=curr.at().add(across.scale(cos(a)*curr.width)).add(normal.scale(sin(a)*curr.depth));
            }
            if(i>0)for(int j=0;j<n;j++){
                int b=(j+1)%n;
                double light=.86+.22*sin(TAU*(j+.5)/n)+.13*cos(TAU*(j+.5)/n);
                int lo=tint(prev.color,light),hi=tint(curr.color,light);
                point(last[j],lo);point(next[j],hi);point(next[b],hi);point(last[b],lo);
            }
            Vec3[] tmp=last;last=next;next=tmp;prev=curr;curr=after;
        }
    }
    void point(Vec3 p,int color){v(p.x,p.y,p.z,color);}
    // A fluted surface of revolution, with aligned vertices at the hem.
    void flutes(int n,int folds,double y0,double r0,double wave0,int c0,double y1,double r1,double wave1,int c1,double flare){
        for(int i=0;i<n;i++){
            double a=TAU*i/n,b=TAU*(i+1)/n;
            double f=cos(a*folds),g=cos(b*folds);
            double k=.95+.11*cos(a-1.8)+.085*cos((a+b)*folds*.5);
            int lo=tint(c0,k),hi=tint(c1,k);
            double x=cos(a)*(1+flare*f),z=sin(a)*(1+flare*f);
            double xx=cos(b)*(1+flare*g),zz=sin(b)*(1+flare*g);
            v(x*r0,y0+wave0*f,z*r0,lo);v(x*r1,y1+wave1*f,z*r1,hi);
            v(xx*r1,y1+wave1*g,zz*r1,hi);v(xx*r0,y0+wave0*g,zz*r0,lo);
        }
    }
    void star(double x,double y,double z,double size,int col){
        push(x,y,z);
        for(int i=0;i<4;i++){
            roll(PI*.5);
            rod(Vec3.ZERO,new Vec3(0,size,0),.36*size,0,col,PEARL);
        }
        bead(0,0,0,size*.31,PEARL);pop();
    }
    void conductor(double k){
        double flutter=sin(t*.119);
        // The tails fan out ahead of the bow, then settle with a delay.
        for(int i=0;i<5;i++){
            double a=i*TAU/5+.32;
            push(0,-.09,0);turn(a);
            double wave=sin(t*.125+i);
            sweep(12,u->{
                double r=.071+(.49+wave*.048+.13*k)*pow(u,1.28);
                double w=.022+.119*pow(sin(PI*pow(u,1.62)),.66);
                return new Section(.056*sin(t*.104-3*u+a)*u,-u*(.48+.043*wave)+.11*k*u,r,
                    w*(1-pow(u,17)),.026*(1-pow(u,10)),mix(LAPIS,FOAM,pow(u,1.64)));
            });
            for(int j=0;j<3;j++){
                double u=.65+.073*j,r=.071+(.49+wave*.048+.13*k)*pow(u,1.28);
                bead(.056*sin(t*.104-3*u+a)*u+.054,-u*(.48+.043*wave)+.11*k*u+.013,r+.033,.017-j*.003,FOAM);
            }
            pop();
        }
        ring(-.415,.012,-.35,.093,NAVY,LAPIS,12);
        ring(-.35,.093,-.125,.063,LAPIS,GLASS,12);
        for(int i=0;i<4;i++)ring(-.36+i*.048,.097-i*.006,-.35+i*.048,.097-i*.006,BLUE,AZURE,12);
        push(0,-.061,0);pitch(-.13+.07*flutter-.15*k);
        orb(0,.1,0,.229,.192,.209,BLUE);
        for(int s:new int[]{-1,1}){
            push(.131*s,.082,.174);turn(s*.46);
            orb(0,0,0,.047,.06,.019,ABYSS);
            orb(0,-.004,.013,.033,.04,.011,0x4cdbb3);
            bead(.005,.01,.023,.012,PEARL);pop();
            push(.055*s,-.055,.15);roll(s*.35);orb(0,0,0,.081,.043,.041,FOAM);pop();
        }
        bead(0,-.057,.19,.038,GLASS);
        // A curled pale tentacle carrying a spiral seal.
        double bend=.065*flutter+.19*k;
        sweep(13,u->new Section(-.127-.42*u,-.034-.066*sin(PI*u)+u*bend,.082+u*.21,
            .046+.052*u,.043+.049*u,mix(AZURE,FOAM,u)));
        push(-.553,bend-.033,.302);turn(-.39);orb(0,0,0,.108,.114,.054,0xffdded);
        sweep(22,u->new Section(.089*u*cos(11*u),.089*u*sin(11*u),.053-.018*u,.009,.009,0xe4aacb));pop();
        sweep(10,u->new Section(.175+.101*sin(u*PI),.09-.19*u,.051+.134*u,.032*(1-u*.8),.033*(1-u*.8),AZURE));
        // Slanted, flared silk top hat with a raised wave brim.
        push(0,.155,0);roll(.55+.056*flutter-.16*k);pitch(.16+.21*k);
        flutes(32,2,-.019,.204,.004,ABYSS,-.026,.358,.066,NAVY,0);
        flutes(32,2,-.026,.358,.066,LAPIS,-.003,.36,.066,AZURE,0);
        flutes(32,2,-.003,.36,.066,NAVY,.012,.201,.005,ABYSS,0);
        ring(0,.213,.104,.217,LAPIS,BLUE,24);
        ring(.098,.221,.112,.223,GLASS,AZURE,24);
        ring(.109,.214,.216,.215,LAPIS,NAVY,24);
        ring(.216,.215,.448,.277,NAVY,ABYSS,24);
        ring(.448,.277,.472,.25,ABYSS,NAVY,24);
        ring(.472,.25,.48,0,NAVY,LAPIS,24);
        for(int i=0;i<4;i++){
            push(0,0,0);turn(i*PI/2+.54);
            sweep(18,u->{
                double h=.182+.24*u+.034*sin(PI*2*u);
                double r=.225+.063*max(0,(h-.216)/.232);
                double a=.4*sin(u*PI*2);
                return new Section(sin(a)*r,h,cos(a)*r,.015,.009,0x116598);
            });
            bead(0,.152,.221,.019,AZURE);pop();
        }
        star(.033,.072,.224,.097,GLASS);
        pop();pop();
    }
    void cheval(double k){
        double beat=sin(t*.18);
        orb(0,-.2,0,.119,.142,.126,BLUE);
        orb(0,-.194,.046,.089,.122,.1,GLASS);
        sweep(7,u->new Section(.015*sin(t*.137)*u,-.282-.132*u,.038*sin(u*PI),.048*(1-u),.049*(1-u),NAVY));
        for(int s:new int[]{-1,1}){
            push(0,-.071,0);turn(s*(.23+.24*beat));
            // Pointed blue cape with an upswept hem.
            sweep(10,u->new Section(s*(.051+.274*u),-.137*sin(PI*u*.88)+.064*k*u,.004-.026*u,
                (.041+.062*sin(PI*u))*(1-u*u),.024*(1-u*u),mix(NAVY,BLUE,u)));
            sweep(9,u->new Section(s*(.136+.176*u),-.179+.137*u*u+.046*k*u,.026-.026*u,
                .013*(1-u),.008,AZURE));
            pop();
        }
        orb(0,-.081,0,.167,.046,.165,NAVY);
        jewel(0,-.124,.164,.058);bead(0,-.114,.197,.031,MINT);
        push(0,.088,0);pitch(.061*beat+.17*k);roll(.056*sin(t*.13));
        orb(0,.011,0,.229,.227,.207,GLASS);
        orb(0,-.054,.038,.181,.151,.187,0x7cddec);
        for(int s:new int[]{-1,1}){
            push(s*.197,-.015,-.005);turn(s*(.37+.32*sin(t*.55)));
            for(int j=0;j<2;j++){
                push(0,-.042*j,0);roll(s*(-.92-j*.38));
                orb(0,.082,0,.048,.128-j*.036,.026,j==0?BLUE:GLASS);pop();
            }
            pop();
            push(s*.133,-.085,.165);turn(s*.59);roll(s*.55);
            orb(0,0,0,.045,.025,.014,ABYSS);
            rod(new Vec3(.013*s,0,0),new Vec3(.068*s,.034,.002),.014,0,ABYSS,NAVY);
            pop();
        }
        orb(0,-.112,.207,.044,.056,.038,AZURE);
        orb(0,.059,.203,.03,.054,.009,MINT);
        ring(.14,.182,.228,.145,AZURE,GLASS,14);
        ring(.228,.145,.314,.091,GLASS,FOAM,14);
        ring(.314,.091,.369,0,FOAM,PEARL,14);
        ring(.077,.235,.135,.212,NAVY,LAPIS,20);
        for(int s:new int[]{-1,1}){
            push(.098*s,.167,.17);roll(s*.21);
            orb(0,0,0,.112,.079,.054,LAPIS);
            orb(.002*s,.018,.041,.095,.021,.015,BLUE);pop();
        }
        bead(0,.167,.23,.049,AZURE);bead(-.016,.186,.269,.014,PEARL);
        pop();
    }
    void duchess(double k){
        double wave=sin(t*.11);
        for(int s:new int[]{-1,1}){
            for(int i=0;i<4;i++){
                double z=.151-i*.119,span=.489+.084*sin(i*1.6);
                double lift=.049*sin(t*.22+i*1.72+s);
                sweep(9,u->new Section(s*(.196+span*sin(u*1.95)*.66),-.1-.299*u*u+lift*u,z*(1+u),
                    (.085+.03*sin(u*PI))*(1-u*u),.067*(1-u*u),mix(GLASS,ABYSS,pow(u,2))));
            }
            push(s*.253,-.13,.204);roll(s*(.153+.071*wave-.43*k));turn(s*.23);
            rod(Vec3.ZERO,new Vec3(.135*s,-.1,.19),.069,.092,GLASS,BLUE);
            push(.135*s,-.1,.186);turn(-s*.34);
            orb(0,0,0,.124,.102,.157,BLUE);
            for(int j:new int[]{-1,1}){
                push(j*.05,0,.035);turn(j*(.24+.54*k+.05*wave));
                sweep(10,u->new Section(-j*.051*u*u,-.123*u*u,.23*u,
                    (.053+.02*sin(u*PI))*(1-u*u),.074*(1-u*u),u<.53?mix(AZURE,FOAM,u*1.85):mix(NAVY,ABYSS,u)));
                pop();
            }
            pop();pop();
        }
        orb(0,-.127,0,.409,.134,.351,GLASS);
        // Each bell panel has its own curved lower border and inlaid teardrop.
        push(0,-.004+.026*wave-.06*k,0);roll(.045*sin(t*.087));pitch(.037*wave-.082*k);
        int n=sides==6?32:64;
        flutes(n,8,-.058,.532,.033,NAVY,-.032,.563,.045,BLUE,.026);
        flutes(n,8,-.032,.563,.045,BLUE,.041,.536,.083,GLASS,.026);
        flutes(n,8,.041,.536,.083,ABYSS,.059,.531,.083,NAVY,.026);
        flutes(n,8,.059,.531,.083,AZURE,.195,.461,.042,0x368dc8,.026);
        flutes(n,8,.195,.461,.042,0x368dc8,.353,.38,.016,LAPIS,.026);
        flutes(n,8,.353,.38,.016,LAPIS,.457,.242,.005,ABYSS,.026);
        flutes(n,8,.457,.242,.005,ABYSS,.506,0,0,NAVY,.026);
        for(int i=0;i<8;i++){
            push(0,0,0);turn(i*PI/4);
            push(0,.19,.498);pitch(-.72);orb(0,0,0,.029,.069,.012,ABYSS);pop();
            bead(.086,.114,.504,.016,GLASS);
            turn(PI/8);orb(0,.287,.409,.028,.033,.021,LAPIS);
            pop();
        }
        // Ruffled bonnet, centre pearl and two sweeping leaves.
        push(0,.466,0);roll(-.157+.057*wave);
        flutes(36,6,0,.323,.035,BLUE,.024,.325,.035,FOAM,.05);
        flutes(36,6,.024,.325,.035,FOAM,.083,.191,.016,AZURE,.05);
        flutes(36,6,.083,.191,.016,AZURE,.109,0,0,BLUE,.05);
        for(int s:new int[]{-1,1}){
            push(0,.063,.041);roll(s*.34);
            orb(.116*s,0,0,.133,.052,.082,s<0?NAVY:GLASS);pop();
        }
        bead(0,.108,.056,.056,AZURE);pop();pop();
        for(int s:new int[]{-1,1}){
            push(s*.101,-.097,.485);roll(-s*.21);orb(0,0,0,.052,.089,.054,FOAM);
            orb(0,.014,.041,.05,.017,.016,LAPIS);bead(.011,.017,.058,.009,PEARL);pop();
        }
    }
    void cantor(double k){
        double pulse=sin(t*.109);
        // Two currents meet at the waist and unravel into independent ribbons.
        for(int s:new int[]{-1,1}){
            push(0,0,0);turn(s*(.19+.12*pulse));
            sweep(17,u->{
                double w=.122*pow(sin(PI*u),.7);
                return new Section(s*(.213+.064*k)*sin(PI*u)+.032*sin(2*PI*u),-.287+.611*u,
                    .079*s*cos(PI*u),w,w*.68,mix(0x28cfee,FOAM,u));
            });
            sweep(16,u->new Section(s*(.255+.054*k)*sin(PI*u),-.243+.529*u,.078*s*cos(PI*u)+.024,
                .023*sin(PI*u),.021*sin(PI*u),mix(ICE,PEARL,u)));
            for(int i=0;i<2;i++){
                double offset=i*.91;
                sweep(18,u->new Section(s*(.142*sin(PI*u)+.078*u*sin(6*u+t*.107+offset))+.157*u,
                    -.261-u*(.45-.23*offset)+.043*sin(t*.165)*u,
                    .132*s*sin(4*u+offset)+.03*u,.056*(1-u*u),.027*(1-u*u),mix(GLASS,ICE,u)));
            }
            pop();
        }
        sweep(16,u->new Section(.05*sin(PI*2*u),-.288+.573*u,-.044,
            .175*pow(sin(u*PI),.86),.109*sin(u*PI),mix(0x38c5fd,FOAM,u)));
        sweep(12,u->new Section(-.014+.19*sin(PI*u),-.257+.46*u,.087,
            .047*sin(PI*u),.035*sin(PI*u),mix(FOAM,GLASS,u)));
        orb(0,.116,0,.131,.21,.132,0x43cefc);
        bead(0,.193,.135,.089,0x524acc);
        star(-.02,.221,.211,.038,PEARL);
        push(0,.39,0);roll(.094*pulse);pitch(.087+.22*k);
        orb(0,0,0,.145,.167,.14,AZURE);
        orb(0,-.04,.048,.117,.091,.114,BLUE);
        orb(0,.057,.018,.162,.104,.144,FOAM);
        for(int s:new int[]{-1,1}){
            push(.059*s,.118,0);roll(-s*.428);
            ring(0,.061,.162,.024,PEARL,ICE,9);ring(.162,.024,.239,0,ICE,PEARL,9);pop();
            jewel(s*.091,.18,.06,.042);
            sweep(21,u->new Section(s*(.133+.133*sin(u*PI*1.56)),.073+.109*cos(PI*2*u),-.031-.119*u,
                .022*(1-u),.02*(1-u),FOAM));
        }
        star(0,.238,0,.086,PEARL);pop();
        for(int j=0;j<14;j++){
            double phase=(t*.016+j*.271)%1,a=j*2.4+t*.041,r=.37+.16*phase;
            double x=r*cos(a),z=r*sin(a),y=phase*1.35-.56;
            double size=.031*sin(PI*phase)*(1+k*.38);
            bead(x,y,z,size,AZURE);bead(x-.008,y+.011,z+.013,size*.45,PEARL);
        }
    }
    void caustics(double k){
        // Water-light caustics below the singer.
        push(0,.031,0);
        for(int j=0;j<3;j++){
            double r=.19+.31*((t*.022+j/3.)%1);
            ring(.001,r,.003,r+.009+.008*k,BLUE,ICE,28);
        }
        pop();
    }
    void perform(int id,double hit){
        switch(id){
            case 0->conductor(hit);
            case 1->cheval(hit);
            case 2->duchess(hit);
            default->cantor(hit);
        }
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
                double y=id==0?.54:id==2?-.39:-.07;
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
            m.push(at.x,at.y-.39*(1-size),at.z);m.turn(atan2(facing.x,facing.z)+.2*sin(clock*.062+id)+2.2*(1-size/(first?.59:1)));
            m.pitch(.054*sin(clock*.09+id)-.23*hit-(id==2?.082:0));
            stack.scale((float)size,(float)size,(float)size);
            m.perform(id,hit);
            m.pop();
            if(id==3&&!first){
                m.push(at.x,center.y,at.z);
                m.caustics(hit);
                m.pop();
            }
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
