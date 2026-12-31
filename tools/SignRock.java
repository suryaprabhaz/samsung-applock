import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.stream.Stream;

// Run with Java 17+ on the original build machine. No network access.
class SignRock {
    static final String ORIGINAL = "c2a30a5aa178b5a38fd41244c34d150848dda30e48434f4332ab2b06d5d94be7";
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
        Path key = args.length==0 ? HOME.resolve(".android/debug.keystore") : Path.of(args[0]);
        if (!Files.isRegularFile(key)) throw new IllegalStateException("Original debug.keystore missing at "+key);
        var store = KeyStore.getInstance(key.toFile(),"android".toCharArray());
        var certificate = store.getCertificate("androiddebugkey");
        if (certificate==null || !sha(certificate.getEncoded()).equals(ORIGINAL))
            throw new SecurityException("This key does not match ROCK v1.3.0. No APK signed.");
        Path input = Path.of("rock-v1.4.1-unsigned.apk");
        if (!sha(Files.readAllBytes(input)).equals(Files.readString(Path.of("unsigned.sha256")).trim()))
            throw new SecurityException("Unsigned APK checksum mismatch.");
        Path output = Path.of("rock-v1.4.1-release.apk");
        if (Files.exists(output)) throw new FileAlreadyExistsException(output.toString());
        run("sign","--ks",key.toString(),"--ks-key-alias","androiddebugkey","--ks-pass","pass:android",
            "--key-pass","pass:android","--v4-signing-enabled","false","--out",output.toString(),input.toString());
        run("verify","--verbose","--print-certs",output.toString());
        String checksum = sha(Files.readAllBytes(output))+"  "+output+"\n";
        Files.writeString(Path.of("SHA256SUMS.txt"),checksum);
        System.out.print(checksum);
    }
}
