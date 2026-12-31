package budget.util;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;

/** Salted SHA-256, repeated many times to slow down guessing. */
public final class Passwords {
    private Passwords() {}

    public static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + digest(password, salt);
    }

    public static boolean matches(String password, String stored) {
        String[] p = stored.split(":");
        return MessageDigest.isEqual(digest(password, Base64.getDecoder().decode(p[0])).getBytes(), p[1].getBytes());
    }

    private static String digest(String password, byte[] salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            byte[] h = md.digest(password.getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 100_000; i++) h = md.digest(h);
            return Base64.getEncoder().encodeToString(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
