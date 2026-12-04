package cm.multicommerce.client;

import java.util.concurrent.Callable;

/** Serializes the full local transaction against account revocation on the same monitor.
 * Does not create a distributed transaction between the two SQLite databases.
 * Lock order: commerce adapter -> access repository. Access code must not call commerce.
 */
public final class SessionTransactionBoundary {
    private final Object monitor;
    private final Runnable validate;
    public SessionTransactionBoundary(Object monitor,Runnable validate) {
        if(monitor==null || validate==null)throw new IllegalArgumentException("BOUNDARY_ARGUMENTS");
        this.monitor=monitor;this.validate=validate;
    }
    public <T> T execute(Callable<T> work) {
        synchronized(monitor) {
            validate.run();
            try {return work.call();}
            catch(RuntimeException|Error error) {throw error;}
            catch(Exception error) {throw new IllegalStateException("TRANSACTION_FAILED",error);}
        }
    }
}
