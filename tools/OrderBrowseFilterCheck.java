import cm.multicommerce.client.OrderBrowseFilter;

public class OrderBrowseFilterCheck {
    public static void main(String[] args) {
        String day = "2026-11-25";
        check(OrderBrowseFilter.matchesDay(day, day));
        check(OrderBrowseFilter.matchesDay(day, day + "T23:59:59Z"));
        check(OrderBrowseFilter.matchesDay(day, day + " 00:01:00"));
        check(!OrderBrowseFilter.matchesDay(day, "2026-11-26T00:00:00Z"));
        check(!OrderBrowseFilter.matchesDay(day, day + "-wrong"));
        check(!OrderBrowseFilter.matchesDay(day, ""));
        check(OrderBrowseFilter.matchesDay(null, ""));
        check(OrderBrowseFilter.matchesLine("A", "Rouge", "A", "Rouge"));
        check(!OrderBrowseFilter.matchesLine("A", "Rouge", "A", "Bleu"));
        check(!OrderBrowseFilter.matchesLine("A", "Rouge", "B", "Rouge"));
        check(OrderBrowseFilter.matchesLine("", "Rouge", "B", "Rouge"));
        check(OrderBrowseFilter.matchesLine("A", "", "A", "Bleu"));
        System.out.println("12 checks passed");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Order browse filter mismatch");
    }
}
