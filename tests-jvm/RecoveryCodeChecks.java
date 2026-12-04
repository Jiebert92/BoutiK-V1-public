import cm.multicommerce.client.RecoveryCode;
import java.util.*;

public final class RecoveryCodeChecks {
    static int passed;
    static void yes(boolean value) {if(!value)throw new AssertionError();}
    static void check(String id,Runnable work) {work.run();passed++;System.out.println("PASS "+id);}
    static void invalid(Runnable work) {
        try {work.run();throw new AssertionError("Expected RECOVERY_INVALID");}
        catch(IllegalArgumentException expected) {yes("RECOVERY_INVALID".equals(expected.getMessage()));}
    }
    public static void main(String[] args) {
        String fixed="0123456789ABCDEF".repeat(4);
        check("generated_format",()->{String code=new String(RecoveryCode.generate());yes(code.matches("[0-9A-F]{8}(-[0-9A-F]{8}){7}"));});
        check("generated_randomness_sample",()->{Set<String> seen=new HashSet<>();for(int i=0;i<1000;i++)yes(seen.add(new String(RecoveryCode.generate())));});
        check("digest_is_sha256",()->{byte[] hash=RecoveryCode.digest("owner-test",fixed.toCharArray());yes(hash.length==32);System.out.println("VECTOR "+HexFormat.of().formatHex(hash));});
        check("formatting_normalized",()->{byte[] a=RecoveryCode.digest("owner-test",fixed.toCharArray());byte[] b=RecoveryCode.digest("owner-test",String.join("-",Collections.nCopies(8,"01234567")).toCharArray());byte[] c=RecoveryCode.digest("owner-test",("01234567".repeat(8)).toCharArray());yes(RecoveryCode.matches(b,c));yes(!RecoveryCode.matches(a,b));});
        check("case_normalized",()->yes(RecoveryCode.matches(RecoveryCode.digest("owner-test",fixed.toCharArray()),RecoveryCode.digest("owner-test",fixed.toLowerCase(Locale.ROOT).toCharArray()))));
        check("whitespace_normalized",()->yes(RecoveryCode.matches(RecoveryCode.digest("owner-test",fixed.toCharArray()),RecoveryCode.digest("owner-test",(" \n"+fixed+"\t").toCharArray()))));
        check("owner_binding",()->yes(!RecoveryCode.matches(RecoveryCode.digest("owner-test",fixed.toCharArray()),RecoveryCode.digest("other-owner",fixed.toCharArray()))));
        check("one_character_change_denied",()->yes(!RecoveryCode.matches(RecoveryCode.digest("owner-test",fixed.toCharArray()),RecoveryCode.digest("owner-test",("F"+fixed.substring(1)).toCharArray()))));
        check("short_code_denied",()->invalid(()->RecoveryCode.digest("owner-test","0123".toCharArray())));
        check("long_code_denied",()->invalid(()->RecoveryCode.digest("owner-test",new char[129])));
        check("extra_hex_denied",()->invalid(()->RecoveryCode.digest("owner-test",(fixed+"0").toCharArray())));
        check("non_hex_denied",()->invalid(()->RecoveryCode.digest("owner-test",("G"+fixed.substring(1)).toCharArray())));
        check("empty_owner_denied",()->invalid(()->RecoveryCode.digest("",fixed.toCharArray())));
        check("null_code_denied",()->invalid(()->RecoveryCode.digest("owner-test",null)));
        check("null_digest_comparison_denied",()->yes(!RecoveryCode.matches(null,new byte[32])));
        System.out.println("TOTAL "+passed);
    }
}
