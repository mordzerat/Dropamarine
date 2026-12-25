package dropamarine;

import java.nio.file.Files;
import java.nio.file.Path;
import static dropamarine.InterfaceFont.Style.*;
import static dropamarine.InterfaceFont.Face.*;

/** Check the installed game's descriptors, their registered textures, and
 * physical pixel alignment at the same scales used by the campaign dialog. */
public class InterfaceFontTest extends Canvas {
    final java.util.Set<String> drawn=new java.util.HashSet<>();
    float scale;
    static void aligned(float n){assert Math.abs(n-Math.round(n))<.001f:n;}
    void quad(float x,float y,float w,float h,float a,int u,int v,int sw,int sh,int c){
        if(v<InterfaceFont.ROW)return;
        int page=(v-InterfaceFont.ROW)/2048;
        var font=InterfaceFont.faces[page];
        drawn.add(TEXTURES[FONT+page]);
        assert u>=0&&u+sw<=font.width&&v%2048+sh<=font.height;
        aligned(x*scale+41.5f);aligned(y*scale-72.25f);
        aligned(w*scale);aligned(h*scale);
    }
    void check(int height){
        scale=(height-64)/720f;
        fontScale(scale,41.5f,72.25f);
        String[] actions={"Attack [A]","Advance [G]","Extract [X]","Back to fight [R]",
            "Drop troops [Enter]","Keep fighting [Esc]","Confirm [Enter]","1. Return to fleet [Enter]",
            "1. Extract [Enter]","2. Keep fighting [Esc]","1. Leave [Esc]","Withdraw [Esc]","Resume [Space]","Overview [Home]","3. Liberate"};
        int[] sizes={106,115,103,205,205,175,210,210,207,207,205,224,133,146,116};
        for(int i=0;i<actions.length;i++)
            assert width(actions[i],CONTROL)<=sizes[i]-6:actions[i]+" at "+height;
        assert width("Heavy infantry",CONTROL)<118;
        assert width("Reinforcements",HEADING)<210;
        assert width("Hold more sites to raise",BODY)<178;
        assert width("AV",BODY)<=width("A",BODY)+width("V",BODY);
        for(var role:InterfaceFont.STYLES){
            String name=fit("Population & Infrastructure",126,role);
            assert width(name,role)<=126;
            text(name,34.9f,77.25f,role,TEXT);
        }
        drawn.clear();
        btn(224,624,106,38,"Attack [A]",false,false);
        assert !drawn.isEmpty()&&drawn.stream().allMatch(s->s.startsWith("orbitron"));
        drawn.clear();
        center("HQ 12",600,300,READOUT,TEXT);
        assert !drawn.isEmpty()&&drawn.stream().allMatch(s->s.startsWith("victor"));
        drawn.clear();
        text("Enter through the door",40,211,BODY,TEXT);
        assert !drawn.isEmpty()&&drawn.stream().allMatch(s->s.startsWith("insignia"));
    }
    public static void main(String[] args)throws Exception{
        var core=Path.of(System.getProperty("dropamarine.core"));
        InterfaceFont.load(path->Files.readString(core.resolve(path)));
        var images=new org.json.JSONObject(Files.readString(Path.of(args[0],"data/config/settings.json")))
            .getJSONObject("graphics").getJSONObject("dropamarine");
        for(var face:InterfaceFont.FACES){
            var font=InterfaceFont.faces[face.ordinal()];
            assert images.getString(TEXTURES[FONT+face.ordinal()]).equals(font.image):face;
            var page=javax.imageio.ImageIO.read(core.resolve(font.image).toFile());
            assert font.width==page.getWidth()&&font.height==page.getHeight():face;
        }
        var g=new InterfaceFontTest();
        assert g.width("AV",BODY)<g.width("A",BODY)+g.width("V",BODY);
        assert CONTROL.select(9)==InterfaceFont.faces[ORBITRON_12.ordinal()];
        assert BODY.select(13)==InterfaceFont.faces[INSIGNIA_21.ordinal()];
        for(int h:new int[]{720,768,800,900,960,1080,1200,1440,1600,2160})g.check(h);
        System.out.println("Campaign font pages, roles, kerning, button widths and pixel alignment passed.");
    }
}
