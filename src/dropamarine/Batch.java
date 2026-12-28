package dropamarine;

import com.fs.starfarer.api.Global;
import java.nio.*;
import org.lwjgl.BufferUtils;
import static org.lwjgl.opengl.GL11.*;

final class Batch extends Canvas {
    private final FloatBuffer buf=BufferUtils.createFloatBuffer(8192*4*8);
    private float opacity;
    private int texture;
    private com.fs.starfarer.api.graphics.SpriteAPI[] textures;
    @Override boolean industry(Battle.Site site,int index,int x,int y,int w,int h){
        if(textures[SITES+index]==null)return false;
        core(SITES+index,x+w*.5f,y+h*.5f,w,h,0,WHITE);
        return true;
    }
    void draw(TacticalPanel panel,float x,float y,float scale,float alpha){
        opacity=alpha;
        if(textures==null){
            textures=new com.fs.starfarer.api.graphics.SpriteAPI[SITES+panel.b.bases.size()+2*panel.b.support.ships.size()];
            for(var face:InterfaceFont.FACES){
                if(InterfaceFont.faces[face.ordinal()]!=null)continue;
                try{
                    InterfaceFont.load(face,Global.getSettings()::loadText);
                }catch(java.io.IOException|IllegalArgumentException e){
                    Global.getLogger(Batch.class).warn("Cannot load "+face.path,e);
                }
            }
            for(int i=0;i<TEXTURES.length;i++)textures[i]=Global.getSettings().getSprite("dropamarine",TEXTURES[i]);
            for(int i=0;i<panel.ships.size();i++)textures[FLEET+i]=panel.ships.get(i).sprite();
            for(var ship:panel.b.support.ships){
                int slot=SupportUI.texture(panel.b,ship);
                textures[slot]=ship.hull.sprite();
                textures[slot+1]=ship.fighter;
            }
            if(panel.session!=null)for(int i=0;i<panel.b.bases.size();i++){
                String id=panel.b.bases.get(i).site.id();
                if(id.isEmpty())continue;
                var industry=panel.session.market.getIndustry(id);
                if(industry==null)continue;
                String image=industry.getCurrentImage();
                if(image!=null&&!image.isBlank())textures[SITES+i]=Global.getSettings().getSprite(image);
            }
        }
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushClientAttrib(GL_CLIENT_VERTEX_ARRAY_BIT);
        glMatrixMode(GL_MODELVIEW);glPushMatrix();
        try{
            float pixel=Global.getSettings().getScreenScaleMult();
            fontScale(scale*pixel,x*pixel,y*pixel);
            glEnable(GL_SCISSOR_TEST);
            glScissor(Math.round(x*pixel),Math.round((y-720*scale)*pixel),
                Math.round(1200*scale*pixel),Math.round(720*scale*pixel));
            glTranslatef(x,y,0);glScalef(scale,-scale,1);
            glDisable(GL_DEPTH_TEST);glDisable(GL_CULL_FACE);glDisable(GL_LIGHTING);
            glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glEnable(GL_TEXTURE_2D);textures[0].bindTexture();texture=0;
            glEnableClientState(GL_VERTEX_ARRAY);glEnableClientState(GL_COLOR_ARRAY);
            glEnableClientState(GL_TEXTURE_COORD_ARRAY);
            buf.clear();panel.paint(this);flush();
        }finally{
            glPopMatrix();glPopClientAttrib();glPopAttrib();
        }
    }
    void flush(){
        if(buf.position()==0)return;
        int n=buf.position()/8;buf.flip();
        glVertexPointer(2,32,buf);
        buf.position(2);glTexCoordPointer(2,32,buf);
        buf.position(4);glColorPointer(4,32,buf);
        glDrawArrays(GL_QUADS,0,n);buf.clear();
    }
    private final boolean[] smoothed=new boolean[TEXTURES.length];
    /** Unit sprites are drawn far below their baked size. Without mipmaps they crawl while moving. */
    void smooth(int i){
        if(smoothed[i])return;
        smoothed[i]=true;
        if(!org.lwjgl.opengl.GLContext.getCapabilities().OpenGL30)return;
        glTexParameteri(GL_TEXTURE_2D,org.lwjgl.opengl.GL12.GL_TEXTURE_MAX_LEVEL,i==FORCES?2:3);
        org.lwjgl.opengl.GL30.glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
    }
    void vertex(float x,float y,float u,float v,int c){
        buf.put(x).put(y).put(u).put(v)
           .put(((c>>16)&255)/255f).put(((c>>8)&255)/255f).put((c&255)/255f).put((c>>>24)*opacity/255f);
    }
    @Override void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){
        if(x+w<-h||y+h<-w||x>1200+h||y>720+w)return;
        int next=v<0?-v:v>=InterfaceFont.ROW?FONT+(v-InterfaceFont.ROW)/2048:v>=24576?LANDER:v>=22528?YARD:v>=20480?PROPS:v>=18432?TORSOS:v>=16384?COLOSSUS:v>=14336?STRIDER:v>=12288?BLAST:v>=10240?ARMOR:v>=8192?DECKS:v>=6144?COLONY:v>=4096?FORCES:v>=2048?1:0;
        if(texture!=next){
            flush();texture=next;
            textures[texture].bindTexture();
            // Never change filtering or generate mipmaps on shared fleet textures.
            if(texture==FORCES||texture==ARMOR||texture>=STRIDER&&texture<=LANDER)smooth(texture);
        }
        if(v>=2048)v%=2048;
        if(buf.remaining()<32)flush();
        float cos=a==0?1:(float)Math.cos(a),sin=a==0?0:(float)Math.sin(a);
        float cx=x+w/2,cy=y+h/2,dx=w*cos/2,dy=w*sin/2,ex=-h*sin/2,ey=h*cos/2;
        // Keep filtered samples within the sprite, especially where biomes meet.
        float l=(u+.5f)/2048,t=1-(v+.5f)/2048,r=(u+sw-.5f)/2048,b=1-(v+sh-.5f)/2048;
        if(texture>=FONT&&texture<FLEET){
            InterfaceFont font=InterfaceFont.faces[texture-FONT];
            float tw=textures[texture].getTextureWidth(),th=textures[texture].getTextureHeight();
            l=tw*u/font.width;r=tw*(u+sw)/font.width;
            t=th*(1-v/(float)font.height);b=th*(1-(v+sh)/(float)font.height);
        }else if(v<0){
            l=b=0;t=textures[texture].getTextureHeight();r=textures[texture].getTextureWidth();
        }
        vertex(cx-dx-ex,cy-dy-ey,l,t,c);
        vertex(cx+dx-ex,cy+dy-ey,r,t,c);
        vertex(cx+dx+ex,cy+dy+ey,r,b,c);
        vertex(cx-dx+ex,cy-dy+ey,l,b,c);
    }
}
