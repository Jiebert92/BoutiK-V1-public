package cm.multicommerce.client;

/** Personal numeric credential; authentication still uses PBKDF2, Keystore and shared throttling. */
public final class PersonalPinPolicy {
    private PersonalPinPolicy() {}
    public static void validate(char[] value) {
        if(value==null || value.length<6 || value.length>12)throw new IllegalArgumentException("PIN_FORMAT");
        boolean repeated=true,ascending=true,descending=true;
        for(int i=0;i<value.length;i++) {
            if(value[i]<'0' || value[i]>'9')throw new IllegalArgumentException("PIN_FORMAT");
            if(i>0) {
                repeated &= value[i]==value[0];
                ascending &= value[i]-value[i-1]==1;
                descending &= value[i-1]-value[i]==1;
            }
        }
        if(repeated || ascending || descending)throw new IllegalArgumentException("PIN_WEAK");
    }
}
