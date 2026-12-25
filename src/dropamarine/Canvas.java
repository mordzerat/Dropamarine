package dropamarine;

import dropamarine.InterfaceFont.Style;
import static dropamarine.InterfaceFont.Style.*;

/** Logical coordinates start at top left. Nonnegative source rows address 2048px sheets. Negative rows select a game texture. */
abstract class Canvas {
    static final int INK=0xff01070c,PANEL=0xff09232c,EDGE=0xff20505f,TEXT=0xffc2ecff,
        MUTED=0xff89a8b9,CYAN=0xff80d5ff,RED=0xffff8052,GOLD=0xffffc800,WHITE=0xffffffff,
        KEY=0xffffdf00,STRIP=0xff194654;
    private static final String[] ART={"atlas","port","marine","squad","arms","forces","colony","decks","armor","blast","strider","colossus","torsos","props","yard","lander","food"};
    static final int MARINE=2,SQUAD=3,ARMS=4,FORCES=5,COLONY=6,DECKS=7,ARMOR=8,BLAST=9,STRIDER=10,COLOSSUS=11,TORSOS=12,PROPS=13,YARD=14,LANDER=15;
    static final int FOOD=LANDER+1,FONT=ART.length,FLEET=FONT+InterfaceFont.FACES.length,SITES=FLEET+Battle.PADS;
    static final String[] TEXTURES=java.util.Arrays.copyOf(ART,FLEET);
    static {
        for(var face:InterfaceFont.FACES)TEXTURES[FONT+face.ordinal()]=face.key;
    }
    Canvas(){fontScale(1,0,0);}
    boolean industry(Battle.Site site,int index,int x,int y,int w,int h){return false;}
    /** Pointer position for hover feedback. The panel parks it off screen beneath a modal window. */
    float hx=-9999,hy=-9999;
    int hot;
    boolean over(float x,float y,float w,float h){return hx>=x&&hy>=y&&hx<x+w&&hy<y+h;}
    static int fade(int c,float a){
        return ((int)((c>>>24)*Math.max(0,Math.min(1,a)))<<24)|(c&0xffffff);
    }
    private float pixels=1,originX,originY;
    private final InterfaceFont[] type=new InterfaceFont[InterfaceFont.STYLES.length];
    private final float[] heights=new float[type.length];
    void fontScale(float scale,float x,float y){
        originX=x;originY=y;
        if(scale==pixels&&type[0]!=null)return;
        pixels=scale;
        for(Style role:InterfaceFont.STYLES){
            float desired=role.cap*pixels;
            InterfaceFont face=role.select(desired);
            type[role.ordinal()]=face;
            heights[role.ordinal()]=face!=null&&Math.abs(face.cap-desired)<=1.25f?face.cap:Math.max(1,Math.round(desired));
        }
    }
    float snapX(float x){return (Math.round(x*pixels+originX)-originX)/pixels;}
    float snapY(float y){return (Math.round(y*pixels-originY)+originY)/pixels;}
    float width(String s,Style style){
        InterfaceFont face=type[style.ordinal()];
        if(face==null)return s.length()*style.cap*.82f;
        return face.line(null,s,0,0,heights[style.ordinal()],style.line,0,pixels);
    }
    String fit(String s,float max,Style style){
        if(width(s,style)<=max)return s;
        int end=s.length();
        while(end>0&&width(s.substring(0,end)+"..",style)>max)end=s.offsetByCodePoints(end,-1);
        return s.substring(0,end)+"..";
    }
    void center(String s,float x,float y,Style style,int c){text(s,x-width(s,style)/2,y,style,c);}
    void right(String s,float x,float y,Style style,int c){text(s,x-width(s,style),y,style,c);}
    void shortcut(String s,float x,float y,int c){
        keys(s,x-width(s,CONTROL)/2,y,CONTROL,c);
    }
    /** Numbered dialog choices and bracketed keys share the campaign highlight. */
    void keys(String s,float x,float y,Style style,int c){
        int keyColor=(c&0xff000000)|(c==MUTED?0xb7a74b:KEY&0xffffff);
        int pos=0;
        if(s.length()>2&&s.charAt(1)=='.'&&s.charAt(2)==' '&&Character.isDigit(s.charAt(0))){
            text(s.substring(0,3),x,y,style,keyColor);
            pos=3;
        }
        while(pos<s.length()){
            int i=s.indexOf('[',pos),j=s.indexOf(']',i+1);
            int end=i<0||j<=i+1?s.length():i+1;
            text(s.substring(pos,end),pos==0?x:x+width(s.substring(0,pos),style),y,style,c);
            if(end==s.length())break;
            String key=s.substring(end,j);
            float left=x+width(s.substring(0,end),style);
            text(key,left,y,style,keyColor);
            fill(snapX(left),snapY(y+style.line-2),width(key,style),1/pixels,keyColor);
            pos=j;
        }
    }
    void core(int texture,float x,float y,float w,float h,float angle,int tint){
        quad(x-w*.5f,y-h*.5f,w,h,angle,0,-texture,1,1,tint);
    }
    abstract void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int color);
    void fill(float x,float y,float w,float h,int color){
        if(w>0&&h>0)quad(x,y,w,h,0,1013,5,4,4,color);
    }
    void edge(float x,float y,float w,float h,int c){
        // Slightly over one unit, or edges fall between pixels when the panel is scaled down.
        float t=1.3f;
        fill(x,y,w,t,c);fill(x,y+h-t,w,t,c);fill(x,y,t,h,c);fill(x+w-t,y,t,h,c);
    }
    void line(float x,float y,float u,float v,float width,int c){
        float dx=u-x,dy=v-y,d=(float)Math.sqrt(dx*dx+dy*dy);
        quad((x+u-d)*.5f,(y+v-width)*.5f,d,width,(float)Math.atan2(dy,dx),1013,5,4,4,c);
    }
    void text(String s,float x,float y,Style style,int c){
        InterfaceFont face=type[style.ordinal()];
        if(face!=null)face.line(this,s,x,y,heights[style.ordinal()],style.line,c,pixels);
    }
    // Paint the two large runway stencils in world space, independent of UI size.
    void stencil(String s,float x,float y,float size,int tint){
        InterfaceFont face=InterfaceFont.faces[InterfaceFont.Face.BOLD_24.ordinal()];
        if(face==null)return;
        float h=size*.62f*pixels;
        float width=face.line(null,s,0,0,h,size,0,pixels);
        face.line(this,s,x-width*.5f,y,h,size,tint,pixels);
    }
    void scan(float x,float y,float w,float h){
        for(float t=y+1;t<y+h;t+=2)fill(x,t,w,1,0x0c63baff);
    }
    void panel(float x,float y,float w,float h){
        fill(x,y,w,h,0xf501070c);
        scan(x,y,w,h);
        edge(x,y,w,h,EDGE);
    }
    void header(float x,float y,float w,String title){
        fill(x,y,w,18,STRIP);
        center(fit(title,w-6,CONTROL),x+w/2,y+1,CONTROL,TEXT);
    }
    void btn(int x,int y,int w,int h,String label,boolean on,boolean disabled){
        btn(x,y,w,h,label,on,disabled,-1);
    }
    void btn(int x,int y,int w,int h,String label,boolean on,boolean disabled,int mnemonic){
        boolean hover=!disabled&&over(x,y,w,h);
        if(hover)hot=x*1000+y+1;
        if(label.isEmpty()){
            fill(x,y,w,h,hover?0xff285a6c:on?STRIP:0xb8000509);
            edge(x,y,w,h,hover?WHITE:on?CYAN:EDGE);
            return;
        }
        int color=disabled?0xff2a3e45:hover?0xff397788:on?0xff295f72:STRIP;
        int bevel=Math.min(7,h/4);
        fill(x,y+bevel,w,h-2*bevel,color);
        for(int i=0;i<bevel;i++){
            fill(x,y+i,w-bevel+i,1,color);
            fill(x+bevel-i,y+h-1-i,w-bevel+i,1,color);
        }
        scan(x+bevel,y,w-2*bevel,h);
        if(hover||on&&!disabled)fill(x+bevel,y+h-1,w-2*bevel,1,hover?WHITE:CYAN);
        float top=y+(h-16)*.5f;
        int ink=disabled?MUTED:hover?WHITE:TEXT;
        if(mnemonic<0){
            shortcut(fit(label,w-6,CONTROL),x+w*.5f,top,ink);
        }else{
            String before=label.substring(0,mnemonic),key=label.substring(mnemonic,mnemonic+1);
            float start=x+(w-width(label,CONTROL))*.5f,left=start+width(before,CONTROL);
            int tint=disabled?0xffb7a74b:KEY;
            text(before,start,top,CONTROL,ink);
            text(key,left,top,CONTROL,tint);
            fill(snapX(left),snapY(top+14),width(key,CONTROL),1/pixels,tint);
            text(label.substring(mnemonic+1),start+width(label.substring(0,mnemonic+1),CONTROL),top,CONTROL,ink);
        }
    }
    void bar(float x,float y,float w,float ratio,int c){
        fill(x,y,w,4,EDGE);fill(x,y,w*Math.max(0,Math.min(1,ratio)),4,c);
    }
    static String cut(String s,int n){return s.length()<=n?s:s.substring(0,n-2)+"..";}
}
