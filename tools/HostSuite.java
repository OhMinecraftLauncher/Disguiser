import com.oceancreation.disguiser.engine.ApkAssembler;
import com.oceancreation.disguiser.engine.CertFactory;
import com.oceancreation.disguiser.engine.ZipBuilder;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Runs several template -> disguised APK scenarios for offline verification. */
public class HostSuite {

    public static void main(String[] args) throws Exception {
        String templatePath = args[0];
        String outDir = args[1];
        String iconPath = args[2];
        byte[] template = Files.readAllBytes(new File(templatePath).toPath());
        CertFactory.KeyMaterial km = CertFactory.generate("Disguiser");
        List<ZipBuilder.Entry> entries = ZipBuilder.read(template);
        byte[] icon = Files.readAllBytes(new File(iconPath).toPath());
        new File(outDir).mkdirs();

        Object[][] cases = {
                {"case1", "com.tencent.mm.d", "1.0.0", 1, "微信", "game", "snake", "", "", "", "", false},
                {"case2", "com.example.a.very.long.package.name.for.testing", "9.9.9-beta build 42", 2100000000,
                        "一个很长很长的应用名称 Very Long Label 1234567890 & symbols!", "none", "", "", "", "", "", false},
                {"case3", "com.android.settings.fake", "12", 34, "Settings", "activity", "",
                        "com.android.settings", ".Settings", "android.intent.action.MAIN", "package:com.android.settings", false},
                {"case4", "com.hidden.no.icon", "1.2.3", 7, "隐藏应用", "game", "mines", "", "", "", "", true},
        };

        for (Object[] c : cases) {
            ApkAssembler.PkgInfo info = new ApkAssembler.PkgInfo();
            info.packageName = (String) c[1];
            info.versionName = (String) c[2];
            info.versionCode = (Integer) c[3];
            info.label = (String) c[4];
            info.noLauncherIcon = (Boolean) c[11];

            Map<String, byte[]> extra = new LinkedHashMap<>();
            String json = "{\"action\":\"" + c[5] + "\",\"game\":\"" + c[6] + "\",\"lang\":\"zh\",\"targetPackage\":\""
                    + c[7] + "\",\"targetActivity\":\"" + c[8] + "\",\"intentAction\":\"" + c[9] + "\",\"data\":\"" + c[10] + "\"}";
            extra.put("assets/disguise_config.json", json.getBytes("UTF-8"));
            for (ZipBuilder.Entry e : entries) {
                if (e.name.toLowerCase().endsWith(".png")) extra.put(e.name, icon);
            }
            byte[] out = ApkAssembler.assemble(template, info, extra, km.privateKey, km.publicKey,
                    Collections.singletonList(km.certDer));
            File f = new File(outDir, c[0] + ".apk");
            Files.write(f.toPath(), out);
            System.out.println("wrote " + f + " (" + out.length + " bytes)");
        }
    }
}
