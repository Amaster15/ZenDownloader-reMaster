import nobility.downloader.utils.GraphicsRecovery;
import java.nio.file.*;

public class GraphicsRecoveryTest {
    public static void main(String[] args) throws Exception {
        String crash = "# A fatal error has been detected by the Java Runtime Environment\n" +
            "# C  [libnvidia-glcore.so.580.178.04+0xabac90]\n" +
            "Command Line: -Xmx3G /app/ZenDownloader-1.4.7.jar\n" +
            "org.jetbrains.skiko.redrawer.LinuxOpenGLRedrawer.draw()V\n";
        check(GraphicsRecovery.isNvidiaRenderingCrash(crash));
        check(!GraphicsRecovery.isNvidiaRenderingCrash(crash.replace("ZenDownloader", "OtherApp")));
        check(!GraphicsRecovery.isNvidiaRenderingCrash(crash.replace("libnvidia-glcore", "libother")));
        check(!GraphicsRecovery.isNvidiaRenderingCrash(crash.replace("LinuxOpenGLRedrawer", "OtherRedrawer")));
        if (args.length > 0) check(GraphicsRecovery.isNvidiaRenderingCrash(Files.readString(Path.of(args[0])).substring(0, 32768)));
        Path root = Files.createTempDirectory("zen-graphics-test-");
        try {
            System.setProperty("os.name", "Linux");
            System.setProperty("user.home", root.toString());
            System.setProperty("user.dir", root.toString());
            System.clearProperty("skiko.renderApi");
            GraphicsRecovery.configure();
            check(System.getProperty("skiko.renderApi") == null);
            Files.writeString(root.resolve("hs_err_pid123.log"), crash);
            System.setProperty("skiko.renderApi", "OPENGL");
            GraphicsRecovery.configure();
            check(System.getProperty("skiko.renderApi").equals("OPENGL"));
            check(!Files.exists(root.resolve(".zen_database/software-rendering")));
            System.clearProperty("skiko.renderApi");
            GraphicsRecovery.configure();
            check(System.getProperty("skiko.renderApi").equals("SOFTWARE"));
            Files.delete(root.resolve("hs_err_pid123.log"));
            System.clearProperty("skiko.renderApi");
            GraphicsRecovery.configure();
            check(System.getProperty("skiko.renderApi").equals("SOFTWARE"));
            System.clearProperty("skiko.renderApi");
            System.setProperty("os.name", "Windows 11");
            GraphicsRecovery.configure();
            check(System.getProperty("skiko.renderApi") == null);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        System.out.println("Graphics recovery checks passed");
    }
    static void check(boolean value) { if (!value) throw new AssertionError(); }
}
