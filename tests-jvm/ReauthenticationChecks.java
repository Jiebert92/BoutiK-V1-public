import cm.multicommerce.client.ReauthenticationWindow;
import java.util.concurrent.atomic.AtomicLong;
public final class ReauthenticationChecks {
    static int passed;
    static void yes(boolean condition) {if(!condition)throw new AssertionError();}
    static void check(String id,Runnable test) {test.run();passed++;System.out.println("PASS "+id);}
    static void denied(Runnable work) {
        try {work.run();throw new AssertionError("Expected REAUTH_REQUIRED");}
        catch(IllegalStateException|IllegalArgumentException expected) {yes("REAUTH_REQUIRED".equals(expected.getMessage()));}
    }
    public static void main(String[] args) {
        check("login_alone_no_approval",()->denied(()->new ReauthenticationWindow(()->0).requireFresh("token")));
        check("fresh_approval",()->{ReauthenticationWindow w=new ReauthenticationWindow(()->0);w.grant("token");w.requireFresh("token");});
        check("before_expiry",()->{AtomicLong c=new AtomicLong();ReauthenticationWindow w=new ReauthenticationWindow(c::get);w.grant("token");c.set(119999);w.requireFresh("token");});
        check("at_expiry",()->{AtomicLong c=new AtomicLong();ReauthenticationWindow w=new ReauthenticationWindow(c::get);w.grant("token");c.set(120000);denied(()->w.requireFresh("token"));});
        check("clock_rollback",()->{AtomicLong c=new AtomicLong(100);ReauthenticationWindow w=new ReauthenticationWindow(c::get);w.grant("token");c.set(99);denied(()->w.requireFresh("token"));});
        check("approval_is_token_bound",()->{ReauthenticationWindow w=new ReauthenticationWindow(()->0);w.grant("token");denied(()->w.requireFresh("other"));});
        check("forget_revokes",()->{ReauthenticationWindow w=new ReauthenticationWindow(()->0);w.grant("token");w.forget("token");denied(()->w.requireFresh("token"));});
        check("clear_revokes_all",()->{ReauthenticationWindow w=new ReauthenticationWindow(()->0);w.grant("one");w.grant("two");w.clear();denied(()->w.requireFresh("one"));denied(()->w.requireFresh("two"));});
        check("renewal_extends_from_reauthentication",()->{AtomicLong c=new AtomicLong();ReauthenticationWindow w=new ReauthenticationWindow(c::get);w.grant("token");c.set(119000);w.grant("token");c.set(120000);w.requireFresh("token");});
        check("empty_token_denied",()->denied(()->new ReauthenticationWindow(()->0).grant("")));
        System.out.println("TOTAL "+passed);
    }
}
