import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.LocalDate;
import java.util.Base64;

/**
 * NeuroOS tester-code tool (run on YOUR computer, never shipped in the app).
 *
 * Usage (single-file Java, JDK 11+; Android Studio's bundled JBR works):
 *   java tools/TesterCodes.java init
 *       Creates the signing key pair ONCE. Prints the public key to paste into TesterAccess.kt.
 *   java tools/TesterCodes.java issue <testerId> [days]
 *       Prints a tester code + tap-to-redeem link valid for [days] (default 365) from today.
 *
 * The PRIVATE key is stored at %USERPROFILE%\.neuroos\tester-signing-key.pk8
 * (override with env var NEUROOS_TESTER_KEY). Back it up somewhere safe and NEVER commit it.
 * Anyone with the private key can create unlimited free Premium codes.
 */
public class TesterCodes {
    private static final String PREFIX = "NEURO1";

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return;
        }
        switch (args[0]) {
            case "init":
                init();
                break;
            case "issue":
                if (args.length < 2) { usage(); return; }
                int days = args.length >= 3 ? Integer.parseInt(args[2]) : 365;
                issue(args[1], days);
                break;
            default:
                usage();
        }
    }

    private static Path privateKeyPath() {
        String env = System.getenv("NEUROOS_TESTER_KEY");
        if (env != null && !env.isEmpty()) return Paths.get(env);
        return Paths.get(System.getProperty("user.home"), ".neuroos", "tester-signing-key.pk8");
    }

    private static void init() throws Exception {
        Path priv = privateKeyPath();
        Path pub = Paths.get(priv.toString().replaceAll("\\.pk8$", "") + ".pub");
        if (Files.exists(priv)) {
            System.err.println("A signing key already exists at " + priv);
            System.err.println("Refusing to overwrite it (codes signed with it would stop working).");
            if (Files.exists(pub)) {
                System.out.println("Existing public key: " + new String(Files.readAllBytes(pub), StandardCharsets.US_ASCII).trim());
            }
            System.exit(1);
        }
        KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
        gen.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = gen.generateKeyPair();
        Files.createDirectories(priv.getParent());
        Files.write(priv, pair.getPrivate().getEncoded());
        String publicB64 = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        Files.write(pub, publicB64.getBytes(StandardCharsets.US_ASCII));
        System.out.println("Private key written to: " + priv + "   <-- BACK THIS UP, NEVER COMMIT IT");
        System.out.println("Public key (paste into TesterAccess.PUBLIC_KEY_B64):");
        System.out.println(publicB64);
    }

    private static void issue(String testerId, int days) throws Exception {
        if (!testerId.matches("[A-Za-z0-9_-]{1,40}")) {
            System.err.println("testerId must be 1-40 chars of letters, digits, '-' or '_' (e.g. smith-elem-sped-01)");
            System.exit(1);
        }
        byte[] keyBytes = Files.readAllBytes(privateKeyPath());
        PrivateKey key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(keyBytes));

        LocalDate expires = LocalDate.now().plusDays(days);
        String payload = testerId + "|" + expires;
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(key);
        signer.update(payload.getBytes(StandardCharsets.UTF_8));
        byte[] sig = signer.sign();

        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String code = PREFIX + "." + b64.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "." + b64.encodeToString(sig);

        System.out.println("Tester:   " + testerId);
        System.out.println("Expires:  " + expires);
        System.out.println("Code:     " + code);
        System.out.println("Link:     neuroos://redeem?code=" + code);
    }

    private static void usage() {
        System.out.println("java tools/TesterCodes.java init");
        System.out.println("java tools/TesterCodes.java issue <testerId> [days=365]");
    }
}
