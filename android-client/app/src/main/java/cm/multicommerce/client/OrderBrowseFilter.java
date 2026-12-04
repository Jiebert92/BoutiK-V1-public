package cm.multicommerce.client;

public final class OrderBrowseFilter {
    private OrderBrowseFilter() {}

    public static boolean matchesDay(String isoDay, String recorded) {
        if (isoDay == null || isoDay.isEmpty()) return true;
        String value = recorded.trim();
        return value.equals(isoDay) || value.startsWith(isoDay + "T") || value.startsWith(isoDay + " ");
    }

    public static boolean matchesLine(String lot, String article, String rowLot, String rowArticle) {
        return (lot.isEmpty() || lot.equals(rowLot)) && (article.isEmpty() || article.equals(rowArticle));
    }
}
