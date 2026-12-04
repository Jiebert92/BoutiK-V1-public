package cm.multicommerce.client;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;

/** A 256-bit offline bearer secret. Only a domain/user-bound digest is stored. */
public final class RecoveryCode {
    private static final char[] HEX="0123456789ABCDEF".toCharArray();
    private RecoveryCode() {}
    public static char[] generate() {
        byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
        char[] result=new char[71];int out=0;
        for(int i=0;i<bytes.length;i++) {
            if(i>0 && i%4==0)result[out++]='-';
            result[out++]=HEX[(bytes[i]>>>4)&15];result[out++]=HEX[bytes[i]&15];
        }
        Arrays.fill(bytes,(byte)0);return result;
    }
    public static byte[] digest(String user,char[] supplied) {
        if(user==null || user.isEmpty() || user.length()>128 || supplied==null || supplied.length>128)
            throw new IllegalArgumentException("RECOVERY_INVALID");
        byte[] canonical=new byte[64];int n=0;
        try {
            for(char c:supplied) {
                if(c=='-' || c==' ' || c=='\n' || c=='\r' || c=='\t')continue;
                if(n>=64)throw new IllegalArgumentException("RECOVERY_INVALID");
                char upper=Character.toUpperCase(c);
                if(!((upper>='0'&&upper<='9')||(upper>='A'&&upper<='F')))
                    throw new IllegalArgumentException("RECOVERY_INVALID");
                canonical[n++]=(byte)upper;
            }
            if(n!=64)throw new IllegalArgumentException("RECOVERY_INVALID");
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            hash.update("opaline.owner-recovery.v1\0".getBytes(StandardCharsets.UTF_8));
            hash.update(user.getBytes(StandardCharsets.UTF_8));hash.update((byte)0);
            return hash.digest(canonical);
        } catch(NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("RECOVERY_CRYPTO_UNAVAILABLE",impossible);
        } finally {Arrays.fill(canonical,(byte)0);}
    }
    public static boolean matches(byte[] actual,byte[] expected) {
        return actual!=null && expected!=null && MessageDigest.isEqual(actual,expected);
    }
}
