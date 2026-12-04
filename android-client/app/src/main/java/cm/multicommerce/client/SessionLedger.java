package cm.multicommerce.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/** In-memory capability registry. Clock is monotonic, injectable for real JVM tests. */
public final class SessionLedger {
    public static final long IDLE_MS = 900_000L;
    public static final long ABSOLUTE_MS = 28_800_000L;
    public static final class Ticket {
        private final String user, store;
        private final long revision, born;
        private long used;
        private Ticket(String user, String store, long revision, long now) {
            this.user=user; this.store=store; this.revision=revision; this.born=now; this.used=now;
        }
        public String getUser() { return user; }
        public String getStore() { return store; }
        public long getRevision() { return revision; }
    }
    private final Map<String,Ticket> tickets = new HashMap<>();
    private final LongSupplier clock;
    public SessionLedger(LongSupplier clock) { this.clock=clock; }
    public synchronized String issue(String user,String store,long revision) {
        if(user==null || user.trim().isEmpty() || store==null || store.trim().isEmpty() || revision<0)
            throw new IllegalArgumentException("SESSION_ARGUMENTS");
        String token=UUID.randomUUID().toString()+UUID.randomUUID().toString();
        tickets.put(token,new Ticket(user,store,revision,clock.getAsLong()));
        return token;
    }
    public synchronized Ticket peek(String token) {
        Ticket ticket=tickets.get(token);
        if(ticket==null) throw new IllegalStateException("SESSION_INVALID");
        return ticket;
    }
    public synchronized Ticket validate(String token,long revision,boolean enabled) {
        Ticket ticket=peek(token); long now=clock.getAsLong();
        if(!enabled || revision!=ticket.revision || now<ticket.used || now<ticket.born) {
            tickets.remove(token);
            throw new IllegalStateException("SESSION_EXPIRED");
        }
        ticket.used=now; return ticket;
    }
    public synchronized Ticket remove(String token) { return tickets.remove(token); }
    public synchronized void revokeUser(String user) { tickets.values().removeIf(t -> t.user.equals(user)); }
    public synchronized void revokeExcept(String user) { tickets.values().removeIf(t -> !t.user.equals(user)); }
    public synchronized void clear() { tickets.clear(); }
}
