import cm.multicommerce.client.CommerceCommandEngine;
import java.util.concurrent.atomic.AtomicInteger;

public final class CommerceCoreChecks {
    static int passed;
    static void yes(boolean value) {if(!value)throw new AssertionError();}
    static void check(String name,Runnable test) {test.run();passed++;System.out.println("PASS "+name);}
    public static void main(String[] args) {
        check("success_snapshot",()->{var r=CommerceCommandEngine.execute(()->{},()->{},()->"snapshot");yes(r.getCommandSucceeded());yes("snapshot".equals(r.getSnapshot()));yes(r.getCommandError()==null);yes(r.getRefreshError()==null);});
        check("command_failure_no_refresh",()->{AtomicInteger calls=new AtomicInteger();var r=CommerceCommandEngine.execute(()->{},()->{throw new IllegalStateException("BUSINESS_RULE");},()->{calls.incrementAndGet();return "bad";});yes(!r.getCommandSucceeded());yes(calls.get()==0);yes("BUSINESS_RULE".equals(r.getCommandError().getMessage()));});
        check("denied_session_no_write",()->{AtomicInteger writes=new AtomicInteger();var r=CommerceCommandEngine.execute(()->{throw new IllegalStateException("SESSION_INVALID");},writes::incrementAndGet,()->"bad");yes(!r.getCommandSucceeded());yes(writes.get()==0);});
        check("refresh_failure_is_not_command_failure",()->{AtomicInteger writes=new AtomicInteger();var r=CommerceCommandEngine.execute(()->{},writes::incrementAndGet,()->{throw new IllegalStateException("READ_FAILED");});yes(r.getCommandSucceeded());yes(writes.get()==1);yes(r.getCommandError()==null);yes("READ_FAILED".equals(r.getRefreshError().getMessage()));});
        check("lock_after_commit_does_not_repeat_write",()->{AtomicInteger checks=new AtomicInteger(),writes=new AtomicInteger(),reads=new AtomicInteger();var r=CommerceCommandEngine.execute(()->{if(checks.incrementAndGet()==2)throw new IllegalStateException("SESSION_INVALID");},writes::incrementAndGet,()->{reads.incrementAndGet();return "bad";});yes(r.getCommandSucceeded());yes(writes.get()==1);yes(reads.get()==0);yes(r.getRefreshError()!=null);});
        check("checked_read_failure_recorded",()->{var r=CommerceCommandEngine.execute(()->{},()->{},()->{throw new Exception("test");});yes(r.getCommandSucceeded());yes(r.getRefreshError()!=null);});
        check("null_snapshot_does_not_reexecute",()->{AtomicInteger writes=new AtomicInteger(),reads=new AtomicInteger();var r=CommerceCommandEngine.execute(()->{},writes::incrementAndGet,()->{reads.incrementAndGet();return null;});yes(r.getCommandSucceeded());yes(writes.get()==1);yes(reads.get()==1);});
        check("fatal_error_not_hidden",()->{boolean propagated=false;try {CommerceCommandEngine.execute(()->{},()->{throw new AssertionError("fatal");},()->"bad");}catch(AssertionError expected){propagated=true;}yes(propagated);});
        System.out.println("TOTAL "+passed);
    }
}
