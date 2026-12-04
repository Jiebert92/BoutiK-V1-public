package cm.multicommerce.client;
public final class SupplierPaymentSplit {
    public final long applied, due, advance;
    private SupplierPaymentSplit(long applied,long due,long advance) {this.applied=applied;this.due=due;this.advance=advance;}
    public static SupplierPaymentSplit of(long bill,long paid) {
        if(bill<0 || paid<0)throw new IllegalArgumentException("PAYMENT_AMOUNT_INVALID");
        long applied=Math.min(bill,paid);
        return new SupplierPaymentSplit(applied,bill-applied,paid-applied);
    }
}
