package cm.multicommerce.client;

public final class ReservationLifecycle {
    private ReservationLifecycle() {}
    public static boolean open(String status) {
        return "CREATED".equals(status) || "CONFIRMED".equals(status) || "READY".equals(status);
    }
    public static boolean allows(String current, String target) {
        if (target == null || target.equals(current)) return false;
        if ("REFUNDED".equals(target)) return "CANCELLED".equals(current) || "EXPIRED".equals(current);
        if (!open(current)) return false;
        return "CANCELLED".equals(target) || "EXPIRED".equals(target) ||
            ("CONFIRMED".equals(target) && "CREATED".equals(current)) || "READY".equals(target);
    }
}
