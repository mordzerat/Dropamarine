package dropamarine;

import com.fs.starfarer.api.ui.Fonts;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** AngelCode fonts from the running game. Select the strike nearest to the
 * desired physical cap height before laying out a single line of text. */
final class InterfaceFont {
    static final int ROW=26624;
    enum Face {
        ORBITRON_12(Fonts.ORBITRON_12), ORBITRON_20(Fonts.ORBITRON_20AA), ORBITRON_24(Fonts.ORBITRON_24AA),
        BOLD_20(Fonts.ORBITRON_20AABOLD), BOLD_24(Fonts.ORBITRON_24AABOLD),
        INSIGNIA_15("graphics/fonts/insignia15LTaa.fnt"), INSIGNIA_21(Fonts.INSIGNIA_LARGE),
        INSIGNIA_25(Fonts.INSIGNIA_VERY_LARGE),
        VICTOR_10(Fonts.VICTOR_10), VICTOR_14("graphics/fonts/victor14.fnt"), VICTOR_21("graphics/fonts/victor21.fnt");

        final String path,key;
        Face(String path){
            this.path=path;
            key=path.substring(path.lastIndexOf('/')+1,path.lastIndexOf('.'));
        }
    }
    static final Face[] FACES=Face.values();
    static final InterfaceFont[] faces=new InterfaceFont[FACES.length];
    interface Source { String read(String path) throws IOException; }
    static void load(Source source) throws IOException {
        for(Face face:FACES)load(face,source);
    }
    static void load(Face face,Source source) throws IOException {
        faces[face.ordinal()]=new InterfaceFont(face,source.read(face.path));
    }

    // Heights are in panel coordinates. The same role can use a different
    // native BMFont at 720p, 1080p and 1440p without changing the hit area.
    enum Style {
        BODY(16,10,Face.INSIGNIA_15,Face.INSIGNIA_21,Face.INSIGNIA_25),
        CONTROL(16,9,Face.ORBITRON_12,Face.ORBITRON_20,Face.ORBITRON_24),
        HEADING(18,11,Face.BOLD_20,Face.BOLD_24),
        TITLE(22,13,Face.BOLD_20,Face.BOLD_24),
        TIMER(25,15,Face.BOLD_20,Face.BOLD_24),
        READOUT(16,9,Face.VICTOR_14,Face.VICTOR_21),
        BADGE(14,6,Face.VICTOR_10,Face.VICTOR_14,Face.VICTOR_21);

        final int line,cap;
        final Face[] options;
        Style(int line,int cap,Face... options){this.line=line;this.cap=cap;this.options=options;}
        InterfaceFont select(float pixels){
            InterfaceFont best=null;
            for(Face face:options){
                InterfaceFont f=faces[face.ordinal()];
                if(f!=null&&(best==null||Math.abs(pixels-f.cap)<Math.abs(pixels-best.cap)))best=f;
            }
            if(best==null)for(InterfaceFont f:faces)if(f!=null)return f;
            return best;
        }
    }
    static final Style[] STYLES=Style.values();

    private record Glyph(int x,int y,int w,int h,int dx,int dy,int advance){}
    private final Glyph[] letters=new Glyph[256];
    private final Map<Integer,Glyph> extended=new HashMap<>();
    private final byte[][] pairs=new byte[256][];
    int width,height,base,cap;
    String image;

    private static int value(String line,String key){
        int start=line.indexOf(key+"=")+key.length()+1,end=line.indexOf(' ',start);
        return Integer.parseInt(line.substring(start,end<0?line.length():end));
    }
    private InterfaceFont(Face face,String data){
        int row=ROW+face.ordinal()*2048;
        for(String line:data.split("\\r?\\n")){
            if(line.startsWith("common ")){
                width=value(line,"scaleW");height=value(line,"scaleH");base=value(line,"base");
            }else if(line.startsWith("page ")){
                image="graphics/fonts/"+line.substring(line.indexOf('"')+1,line.lastIndexOf('"'));
            }else if(line.startsWith("char ")){
                int id=value(line,"id");
                if(id<0)continue;
                Glyph a=new Glyph(value(line,"x"),row+value(line,"y"),value(line,"width"),value(line,"height"),
                    value(line,"xoffset"),value(line,"yoffset"),value(line,"xadvance"));
                if(id<letters.length)letters[id]=a;else extended.put(id,a);
            }else if(line.startsWith("kerning ")){
                int first=value(line,"first"),second=value(line,"second");
                if(first<0||first>255||second<0||second>255)continue;
                if(pairs[first]==null)pairs[first]=new byte[256];
                pairs[first][second]=(byte)value(line,"amount");
            }
        }
        if(width<=0||height<=0||letters['?']==null||letters['A']==null||image==null)
            throw new IllegalArgumentException(face.path);
        cap=letters['A'].h;
    }
    private Glyph glyph(int c){
        Glyph glyph=c<256?letters[c]:extended.get(c);
        return glyph!=null?glyph:letters['?'];
    }
    /** The same pen positions drive alignment and drawing. Fractional
     * advances accumulate along the line, only the final edges snap. */
    float line(Canvas g,String s,float x,float y,float height,float line,int tint,float scale){
        float k=height/cap;
        float pen=0;
        float top=y+line*.5f+(height*.5f-base*k)/scale;
        int shadow=tint&0xff000000;
        int prev=0;
        for(int i=0;i<s.length();){
            int c=s.codePointAt(i);i+=Character.charCount(c);
            Glyph a=glyph(c);
            if(prev<256&&c<256&&pairs[prev]!=null)pen+=pairs[prev][c]*k;
            if(g!=null&&c!=' '&&a.w>0&&a.h>0){
                float left=g.snapX(x+(pen+a.dx*k)/scale),t=g.snapY(top+a.dy*k/scale);
                float w=Math.max(1,Math.round(a.w*k))/scale,h=Math.max(1,Math.round(a.h*k))/scale;
                g.quad(left+1/scale,t+1/scale,w,h,0,a.x,a.y,a.w,a.h,shadow);
                g.quad(left,t,w,h,0,a.x,a.y,a.w,a.h,tint);
            }
            pen+=a.advance*k;
            prev=c;
        }
        return pen/scale;
    }
}
