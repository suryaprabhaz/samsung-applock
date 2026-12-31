import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.stream.Stream;

// Run with Java 17+ on a trusted build machine. No network access.
class SignRock {
    static final String ORIGINAL = "fcc802998925a0aa0e894d82aad8702241a8088d72abf8c09332353ab9f1b61f";
    static final Path HOME = Path.of(System.getProperty("user.home"));

    static String sha(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    static Path signerJar() throws Exception {
        for (String sdk : Arrays.asList(System.getenv("ANDROID_HOME"),System.getenv("ANDROID_SDK_ROOT"),
                HOME+"/AppData/Local/Android/Sdk", HOME+"/Library/Android/sdk", HOME+"/Android/Sdk")) {
            if (sdk == null) continue;
            Path tools = Path.of(sdk,"build-tools");
            if (!Files.isDirectory(tools)) continue;
            try (Stream<Path> paths = Files.list(tools)) {
                var jar = paths.sorted(Comparator.reverseOrder()).map(p -> p.resolve("lib/apksigner.jar"))
                        .filter(Files::isRegularFile).findFirst();
                if (jar.isPresent()) return jar.get();
            }
        }
        throw new IllegalStateException("Set ANDROID_HOME to the Android SDK containing build-tools.");
    }

    static void run(String... args) throws Exception {
        var cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElseThrow(),"-jar",signerJar().toString()));
        cmd.addAll(List.of(args));
        if (new ProcessBuilder(cmd).inheritIO().start().waitFor()!=0)
            throw new IllegalStateException("Android signing tool failed.");
    }

    public static void main(String[] args) throws Exception {
        if (args.length!=3 || !args[2].matches("[0-9]+[.][0-9]+[.][0-9]+"))
            throw new IllegalArgumentException("Supply keystore path, password file path and release version.");
        Path key=Path.of(args[0]);
        Path pass=Path.of(args[1]);
        char[] password=Files.readString(pass).strip().toCharArray();
        try {
            var store=KeyStore.getInstance(key.toFile(),password);
            var certificate=store.getCertificate("rock");
            if (certificate==null || !sha(certificate.getEncoded()).equals(ORIGINAL))
                throw new SecurityException("Expected the ROCK 1.4.2 release key. No APK signed.");
        } finally { Arrays.fill(password,'\0'); }
        Path input=Path.of("app/build/outputs/apk/release/app-release-unsigned.apk");
        Path dir=Files.createDirectories(Path.of("build","dist"));
        Path output=dir.resolve("rock-v"+args[2]+"-release.apk");
        if (Files.exists(output)) throw new FileAlreadyExistsException(output.toString());
        run("sign","--ks",key.toString(),"--ks-key-alias","rock","--ks-pass","file:"+pass,
            "--v4-signing-enabled","false","--out",output.toString(),input.toString());
        run("verify","--verbose","--print-certs",output.toString());
        String checksum = sha(Files.readAllBytes(output))+"  "+output.getFileName()+"\n";
        Files.writeString(dir.resolve("SHA256SUMS.txt"),checksum);
        System.out.print(checksum);
    }
}
