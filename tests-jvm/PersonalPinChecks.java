import cm.multicommerce.client.PersonalPinPolicy;
public final class PersonalPinChecks {
    static int passed;
    static void good(String pin) {PersonalPinPolicy.validate(pin.toCharArray());passed++;}
    static void bad(String pin,String code) {
        try {PersonalPinPolicy.validate(pin==null?null:pin.toCharArray());throw new AssertionError("Expected "+code);}
        catch(IllegalArgumentException expected) {if(!code.equals(expected.getMessage()))throw new AssertionError(expected);}
        passed++;
    }
    public static void main(String[] args) {
        good("482957");good("583917204826");good("004826");
        bad(null,"PIN_FORMAT");bad("12345","PIN_FORMAT");bad("5839172048261","PIN_FORMAT");
        bad("abcdef","PIN_FORMAT");bad("123 56","PIN_FORMAT");bad("１２３４５６","PIN_FORMAT");
        bad("111111","PIN_WEAK");bad("000000","PIN_WEAK");bad("123456","PIN_WEAK");bad("987654","PIN_WEAK");
        System.out.println("TOTAL "+passed);
    }
}
