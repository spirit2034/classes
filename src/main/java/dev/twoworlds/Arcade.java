package dev.twoworlds;

// Pixel silhouettes with a bright perimeter and a separate shaded extrusion.
final class Arcade {
    static final String[] STAR={
        "       w     w       ww  ",
        "      wkw   wkw     wkkw ",
        "  wwwwkkwwwwwkwwwwwwkkkkw",
        " wkyyyyyyyyyyyyyyyyyyyyyw",
        "wkkkwwwwwkkwwwwwwwwwwwkkw",
        "wkkyyywyyykrrrrrrrrrrrkkw",
        " wkyywwwyykyyyyyyyyyyykkw",
        " wkywwwwwykkkkkkkkkkkkkkw",
        "  wkywywykkwwwwwwwwwwwww",
        "  wkkrrrkkwkww           ",
        "  wkrkkkwwkww            ",
        " wkrwrkw www             ",
        " wkrwkw                  ",
        "wkkrrkw                  ",
        "wkkkkkw                  ",
        " wwwww                   "};
    static final String[] PAN={
        "     wwwwwwww                  ",
        "   wwkkkkkkkkww                ",
        "  wkklllllllpkkw               ",
        " wkklpppppppppkkw              ",
        " wklpppppppppppkw           www",
        "wklpppppppppppppwww      wwwkgw",
        "wklpppppppppppppkkkwwwwwwkggggw",
        "wklpppppppppppppkkkggggggggkww ",
        "wkppppppppppppppkkkkkkkkkwww   ",
        " wkkppppppppppkkwwwwwwwww      ",
        " wkklppppppppkkkw               ",
        "  wkkllllllllkkw                ",
        "   wwkkkkkkkkww                 ",
        "     wwwwwwww                   "};
    static char at(String[] a,int x,int y){
        return y<0||y>=a.length||x<0||x>=a[y].length()?' ':a[y].charAt(x);
    }
    static void draw(PlayersOfTheTide m,String[] art,float unit,int ox,int oy,double depth){
        m.pose.scale(unit,unit,unit);
        for(int j=0;j<art.length;j++)for(int i=0;i<art[j].length();i++){
            char ch=at(art,i,j);
            if(ch==' ')continue;
            int color=switch(ch){
                case 'w'->0xffffff;case 'y'->0xffe332;case 'r'->0xff633d;
                case 'g'->0x43ed85;case 'p'->0x413662;case 'l'->0x998de8;default->0x0c0817;
            };
            double x=i-ox,y=oy-j;
            for(int f:new int[]{-1,1}){
                double z=depth*f;
                int c=0xff000000|color;
                m.v(x,y,z,c);m.v(x+1,y,z,c);m.v(x+1,y+1,z,c);m.v(x,y+1,z,c);
            }
            for(int k=0;k<4;k++){
                int u=k==1||k==2?1:0,v=k>=2?1:0,du=k==0?1:k==2?-1:0,dv=k==1?1:k==3?-1:0;
                if(at(art,i+dv,j+du)!=' ')continue;
                int c=k==2?0xfff5edff:k==0?0xff46345f:0xff9583bd;
                m.v(x+u,y+v,-depth,c);m.v(x+u+du,y+v+dv,-depth,c);
                m.v(x+u+du,y+v+dv,depth,c);m.v(x+u,y+v,depth,c);
            }
        }
    }
}
