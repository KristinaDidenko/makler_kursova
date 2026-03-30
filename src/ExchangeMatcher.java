import java.util.ArrayList;
import java.util.List;

public final class ExchangeMatcher {
    private static final double MAX_AREA_DIFFERENCE = 0.10;

    private ExchangeMatcher() {
    }

    public static boolean matches(Apartment expected, Apartment offered) {
        if (expected == null || offered == null) {
            return false;
        }

        if (expected.getRooms() != offered.getRooms()) {
            return false;
        }

        if (expected.getFloor() != offered.getFloor()) {
            return false;
        }

        return calculateAreaDifference(expected.getArea(), offered.getArea()) <= MAX_AREA_DIFFERENCE;
    }

    public static boolean requestsMatch(ExchangeRequest left, ExchangeRequest right) {
        if (left == null || right == null) {
            return false;
        }

        if (left.getId() != 0 && left.getId() == right.getId()) {
            return false;
        }

        return matches(left.getDesired(), right.getAvailable())
            && matches(left.getAvailable(), right.getDesired());
    }

    public static ExchangeRequest findFirstMatch(List<ExchangeRequest> catalog, ExchangeRequest candidate) {
        for (ExchangeRequest request : catalog) {
            if (requestsMatch(candidate, request)) {
                return request;
            }
        }
        return null;
    }

    public static List<ExchangeRequest> findMatches(List<ExchangeRequest> catalog, ExchangeRequest candidate) {
        List<ExchangeRequest> matches = new ArrayList<>();
        for (ExchangeRequest request : catalog) {
            if (requestsMatch(candidate, request)) {
                matches.add(request);
            }
        }
        return matches;
    }

    private static double calculateAreaDifference(double first, double second) {
        double baseline = Math.max(Math.abs(first), Math.abs(second));
        if (baseline == 0) {
            return 0;
        }
        return Math.abs(first - second) / baseline;
    }
}
