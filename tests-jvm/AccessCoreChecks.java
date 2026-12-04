import cm.multicommerce.client.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** No Android stubs: compiles and executes the actual production Java classes. */
public final class AccessCoreChecks {
    static int passed=0;
    static void check(String id,Runnable test) {test.run();passed++;System.out.println("PASS "+id);}
    static void expect(String message,Runnable action) {
        try {action.run();} catch(IllegalStateException|IllegalArgumentException e) {
            if(!message.equals(e.getMessage()))throw new AssertionError("Expected "+message+", got "+e.getMessage());
            return;
        }
        throw new AssertionError("Expected failure "+message);
    }
    static void yes(boolean condition) {if(!condition)throw new AssertionError();}
    static void await(CountDownLatch latch) {
        try {if(!latch.await(5,TimeUnit.SECONDS))throw new AssertionError("Latch timeout");}
        catch(InterruptedException e) {Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    static void join(Thread thread) {
        try {thread.join(5000);yes(!thread.isAlive());}
        catch(InterruptedException e) {Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    public static void main(String[] args) {
        check("session_identity",() -> {SessionLedger l=new SessionLedger(()->0);String t=l.issue("u","s",1);yes(l.validate(t,1,true).getUser().equals("u"));yes(l.peek(t).getStore().equals("s"));});
        check("unknown_token_denied",() -> expect("SESSION_INVALID",()->new SessionLedger(()->0).peek("unknown")));
        check("empty_user_denied",() -> expect("SESSION_ARGUMENTS",()->new SessionLedger(()->0).issue(" ","s",0)));
        check("empty_store_denied",() -> expect("SESSION_ARGUMENTS",()->new SessionLedger(()->0).issue("u","",0)));
        check("negative_revision_denied",() -> expect("SESSION_ARGUMENTS",()->new SessionLedger(()->0).issue("u","s",-1)));
        check("idle_before_boundary",() -> {AtomicLong c=new AtomicLong();SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);c.set(SessionLedger.IDLE_MS-1);l.validate(t,0,true);});
        check("idle_at_boundary",() -> {AtomicLong c=new AtomicLong();SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);c.set(SessionLedger.IDLE_MS);expect("SESSION_EXPIRED",()->l.validate(t,0,true));});
        check("expired_token_removed",() -> {AtomicLong c=new AtomicLong();SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);c.set(SessionLedger.IDLE_MS);expect("SESSION_EXPIRED",()->l.validate(t,0,true));expect("SESSION_INVALID",()->l.peek(t));});
        check("activity_renews_idle",() -> {AtomicLong c=new AtomicLong();SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);c.set(800_000);l.validate(t,0,true);c.set(1_600_000);l.validate(t,0,true);});
        check("absolute_limit_not_extended",() -> {AtomicLong c=new AtomicLong();SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);for(long n=800_000;n<SessionLedger.ABSOLUTE_MS;n+=800_000){c.set(n);l.validate(t,0,true);}c.set(SessionLedger.ABSOLUTE_MS);expect("SESSION_EXPIRED",()->l.validate(t,0,true));});
        check("clock_rollback_denied",() -> {AtomicLong c=new AtomicLong(100);SessionLedger l=new SessionLedger(c::get);String t=l.issue("u","s",0);c.set(99);expect("SESSION_EXPIRED",()->l.validate(t,0,true));});
        check("disabled_account_denied",() -> {SessionLedger l=new SessionLedger(()->0);String t=l.issue("u","s",0);expect("SESSION_EXPIRED",()->l.validate(t,0,false));});
        check("changed_revision_denied",() -> {SessionLedger l=new SessionLedger(()->0);String t=l.issue("u","s",1);expect("SESSION_EXPIRED",()->l.validate(t,2,true));});
        check("revoke_user_all_stores",() -> {SessionLedger l=new SessionLedger(()->0);String a=l.issue("u","a",0),b=l.issue("u","b",0),c=l.issue("other","a",0);l.revokeUser("u");expect("SESSION_INVALID",()->l.peek(a));expect("SESSION_INVALID",()->l.peek(b));l.peek(c);});
        check("revoke_except_owner",() -> {SessionLedger l=new SessionLedger(()->0);String a=l.issue("owner","a",0),b=l.issue("u","b",0);l.revokeExcept("owner");l.peek(a);expect("SESSION_INVALID",()->l.peek(b));});
        check("lock_all",() -> {SessionLedger l=new SessionLedger(()->0);String a=l.issue("u","a",0);l.clear();expect("SESSION_INVALID",()->l.peek(a));});
        check("token_uniqueness",() -> {SessionLedger l=new SessionLedger(()->0);Set<String> seen=new HashSet<>();for(int i=0;i<1000;i++)yes(seen.add(l.issue("u","s",0)));});
        check("remove_returns_identity",() -> {SessionLedger l=new SessionLedger(()->0);String a=l.issue("u","a",0);yes(l.remove(a).getUser().equals("u"));expect("SESSION_INVALID",()->l.peek(a));});
        check("single_flight",() -> {AccessRequestGate g=new AccessRequestGate();yes(g.begin()>0);yes(g.begin()==-1);});
        check("finish_allows_next",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.begin();yes(g.finish(a));yes(g.begin()>a);});
        check("duplicate_finish_denied",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.begin();yes(g.finish(a));yes(!g.finish(a));});
        check("lock_discards_late_result",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.begin();g.cancel();yes(!g.isCurrent(a));yes(!g.finish(a));});
        check("stale_finish_does_not_clear_new_request",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.begin();g.cancel();long b=g.begin();yes(!g.finish(a));yes(g.isCurrent(b));yes(g.begin()==-1);});
        check("closed_gate_denies_requests",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.begin();g.close();yes(g.begin()==-1);yes(!g.isCurrent(a));});
        check("repeated_cancel_is_monotonic",() -> {AccessRequestGate g=new AccessRequestGate();long a=g.cancel();yes(g.cancel()>a);});
        check("hash_deterministic_and_256_bits",() -> {String salt="AAECAwQFBgcICQoLDA0ODw==";byte[] a=PasswordHasher.derive("test-only-passphrase".toCharArray(),salt),b=PasswordHasher.derive("test-only-passphrase".toCharArray(),salt);yes(a.length==32);yes(PasswordHasher.matches(a,b));System.out.println("VECTOR "+HexFormat.of().formatHex(a));});
        check("hash_salt_changes_result",() -> {byte[] a=PasswordHasher.derive("test-only-passphrase".toCharArray(),"AAECAwQFBgcICQoLDA0ODw=="),b=PasswordHasher.derive("test-only-passphrase".toCharArray(),"AAAAAAAAAAAAAAAAAAAAAA==");yes(!PasswordHasher.matches(a,b));});
        check("hash_password_changes_result",() -> {String salt="AAAAAAAAAAAAAAAAAAAAAA==";yes(!PasswordHasher.matches(PasswordHasher.derive("test-only-passphrase".toCharArray(),salt),PasswordHasher.derive("another-test-passphrase".toCharArray(),salt)));});
        check("hash_low_work_factor_denied",() -> expect("HASH_PARAMETERS",()->PasswordHasher.derive("x".toCharArray(),"AAAAAAAAAAAAAAAAAAAAAA==",1)));
        check("hash_high_work_factor_denied",() -> expect("HASH_PARAMETERS",()->PasswordHasher.derive("x".toCharArray(),"AAAAAAAAAAAAAAAAAAAAAA==",1_200_001)));
        check("hash_bad_salt_denied",() -> expect("HASH_SALT",()->PasswordHasher.derive("x".toCharArray(),"AA==")));
        check("hash_oversize_password_denied",() -> expect("HASH_PARAMETERS",()->PasswordHasher.derive(new char[129],"AAAAAAAAAAAAAAAAAAAAAA==")));
        check("salt_random_and_128_bits",() -> {String a=PasswordHasher.salt(),b=PasswordHasher.salt();yes(!a.equals(b));yes(Base64.getDecoder().decode(a).length==16);});
        check("comparison_handles_null",() -> yes(!PasswordHasher.matches(null,new byte[32])));
        check("boundary_returns_value",() -> {Object m=new Object();SessionTransactionBoundary b=new SessionTransactionBoundary(m,()->{});yes(b.execute(()->"ok").equals("ok"));});
        check("boundary_null_is_not_replayed",() -> {AtomicLong n=new AtomicLong();SessionTransactionBoundary b=new SessionTransactionBoundary(new Object(),()->{});yes(b.execute(()->{n.incrementAndGet();return null;})==null);yes(n.get()==1);});
        check("boundary_denies_before_work",() -> {AtomicBoolean ran=new AtomicBoolean();SessionTransactionBoundary b=new SessionTransactionBoundary(new Object(),()->{throw new IllegalStateException("SESSION_INVALID");});expect("SESSION_INVALID",()->b.execute(()->{ran.set(true);return 1;}));yes(!ran.get());});
        check("boundary_propagates_runtime_failure",() -> {SessionTransactionBoundary b=new SessionTransactionBoundary(new Object(),()->{});expect("BUSINESS_RULE",()->b.execute(()->{throw new IllegalStateException("BUSINESS_RULE");}));});
        check("boundary_wraps_checked_failure",() -> {SessionTransactionBoundary b=new SessionTransactionBoundary(new Object(),()->{});expect("TRANSACTION_FAILED",()->b.execute(()->{throw new Exception("test");}));});
        check("boundary_is_reentrant",() -> {Object m=new Object();SessionTransactionBoundary b=new SessionTransactionBoundary(m,()->{synchronized(m){}});yes(b.execute(()->b.execute(()->7))==7);});
        check("revocation_waits_for_running_transaction",() -> {
            Object m=new Object();AtomicBoolean valid=new AtomicBoolean(true);List<String> order=Collections.synchronizedList(new ArrayList<>());
            CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1),revokeAttempt=new CountDownLatch(1);
            AtomicReference<Throwable> failure=new AtomicReference<>();
            SessionTransactionBoundary b=new SessionTransactionBoundary(m,()->{if(!valid.get())throw new IllegalStateException("SESSION_INVALID");});
            Thread transaction=new Thread(()->{try {b.execute(()->{order.add("begin");started.countDown();await(release);order.add("commit");return 1;});}catch(Throwable e){failure.set(e);}});
            Thread revoke=new Thread(()->{try {revokeAttempt.countDown();synchronized(m){valid.set(false);order.add("revoke");}}catch(Throwable e){failure.set(e);}});
            transaction.start();await(started);revoke.start();await(revokeAttempt);release.countDown();join(transaction);join(revoke);
            yes(failure.get()==null);yes(order.equals(Arrays.asList("begin","commit","revoke")));
            expect("SESSION_INVALID",()->b.execute(()->1));
        });
        check("revoked_before_boundary_never_starts",() -> {Object m=new Object();AtomicBoolean valid=new AtomicBoolean(true),ran=new AtomicBoolean();SessionTransactionBoundary b=new SessionTransactionBoundary(m,()->{if(!valid.get())throw new IllegalStateException("SESSION_INVALID");});synchronized(m){valid.set(false);}expect("SESSION_INVALID",()->b.execute(()->{ran.set(true);return 1;}));yes(!ran.get());});
        check("boundary_lock_released_after_failure",() -> {Object m=new Object();SessionTransactionBoundary b=new SessionTransactionBoundary(m,()->{});expect("BUSINESS_RULE",()->b.execute(()->{throw new IllegalStateException("BUSINESS_RULE");}));AtomicBoolean ran=new AtomicBoolean();Thread next=new Thread(()->b.execute(()->{ran.set(true);return 1;}));next.start();join(next);yes(ran.get());});
        System.out.println("TOTAL "+passed);
    }
}
