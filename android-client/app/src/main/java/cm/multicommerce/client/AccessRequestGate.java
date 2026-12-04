package cm.multicommerce.client;

/** Serial UI requests; cancelled generations may never publish a session again. */
public final class AccessRequestGate {
    private long generation=0L;
    private boolean busy=false,closed=false;
    public synchronized long begin() {
        if(closed || busy) return -1L;
        busy=true; return ++generation;
    }
    public synchronized boolean isCurrent(long request) { return !closed && request==generation; }
    public synchronized boolean finish(long request) {
        if(!busy || !isCurrent(request)) return false;
        busy=false; return true;
    }
    public synchronized long cancel() { busy=false; return ++generation; }
    public synchronized long generation() { return generation; }
    public synchronized void close() { cancel(); closed=true; }
}
