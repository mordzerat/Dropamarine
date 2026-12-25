import com.fs.starfarer.api.ModPlugin;

public class SmokeTest {
    public static void main(String[] args) throws Exception {
        ModPlugin plugin = Class.forName(args[0]).asSubclass(ModPlugin.class).getConstructor().newInstance();
        plugin.onApplicationLoad();
        System.out.println("Loaded " + plugin.getClass().getName() + " from the packaged JAR.");
    }
}
