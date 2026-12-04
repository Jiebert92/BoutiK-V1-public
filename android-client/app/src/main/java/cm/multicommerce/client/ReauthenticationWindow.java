package cm.multicommerce.client;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** A short-lived in-memory approval; normal login alone never grants sensitive administration. */
public final class ReauthenticationWindow {
    public static final long VALID_MS=120_000L;
    private final Map<String,Long> approvals=new HashMap<>();
    private final LongSupplier clock;
    public ReauthenticationWindow(LongSupplier clock) {this.clock=clock;}
    public synchronized void grant(String token) {
        if(token==null || token.isEmpty())throw new IllegalArgumentException("REAUTH_REQUIRED");
        long now=clock.getAsLong();
        approvals.values().removeIf(at -> now<at || now-at>=VALID_MS);
        approvals.put(token,now);
    }
    public synchronized void requireFresh(String token) {
        Long at=approvals.get(token);long now=clock.getAsLong();
        if(at==null || now<at || now-at>=VALID_MS) {
            approvals.remove(token);throw new IllegalStateException("REAUTH_REQUIRED");
        }
    }
    public synchronized void forget(String token) {approvals.remove(token);}
    public synchronized void clear() {approvals.clear();}
}
