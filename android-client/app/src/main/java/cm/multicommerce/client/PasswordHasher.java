package cm.multicommerce.client;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Actual production PBKDF2 implementation, executable on a plain JVM. */
public final class PasswordHasher {
    private PasswordHasher() {}
    public static final int ITERATIONS=600_000;
    public static String salt() {
        byte[] bytes=new byte[16]; new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
    public static byte[] derive(char[] password,String salt) { return derive(password,salt,ITERATIONS); }
    public static byte[] derive(char[] password,String salt,int iterations) {
        if(password==null || password.length>128 || iterations<600_000 || iterations>1_200_000)
            throw new IllegalArgumentException("HASH_PARAMETERS");
        byte[] bytes=Base64.getDecoder().decode(salt);
        if(bytes.length!=16) throw new IllegalArgumentException("HASH_SALT");
        PBEKeySpec spec=new PBEKeySpec(password,bytes,iterations,256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch(java.security.GeneralSecurityException error) {
            throw new IllegalStateException("HASH_UNAVAILABLE",error);
        } finally { spec.clearPassword(); Arrays.fill(bytes,(byte)0); }
    }
    public static boolean matches(byte[] actual,byte[] expected) {
        return actual!=null && expected!=null && MessageDigest.isEqual(actual,expected);
    }
}
