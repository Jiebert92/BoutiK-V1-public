package cm.multicommerce.client;

import java.util.concurrent.Callable;

/** Pure execution result: a failed refresh must never turn a committed write into a retry. */
public final class CommerceCommandEngine {
    private CommerceCommandEngine() {}
    public static final class Outcome<T> {
        private final boolean commandSucceeded;
        private final T snapshot;
        private final Throwable commandError,refreshError;
        private Outcome(boolean succeeded,T snapshot,Throwable commandError,Throwable refreshError) {
            this.commandSucceeded=succeeded;this.snapshot=snapshot;
            this.commandError=commandError;this.refreshError=refreshError;
        }
        public boolean getCommandSucceeded() {return commandSucceeded;}
        public T getSnapshot() {return snapshot;}
        public Throwable getCommandError() {return commandError;}
        public Throwable getRefreshError() {return refreshError;}
    }
    public static <T> Outcome<T> execute(Runnable validate,Runnable command,Callable<T> refresh) {
        try {validate.run();command.run();}
        catch(Exception error) {return new Outcome<>(false,null,error,null);}
        try {validate.run();return new Outcome<>(true,refresh.call(),null,null);}
        catch(Exception error) {return new Outcome<>(true,null,null,error);}
    }
}
