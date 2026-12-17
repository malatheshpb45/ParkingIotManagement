package interfaces;

import java.util.Map;

/**
 * Interface for components that produce summary metrics and reports.
 * // OOP: Interface with default method
 */
public interface Reportable {

    Map<String, Object> generateSummary();

    // OOP: Default method converting summary map into readable text
    default String toReportString() {
        Map<String, Object> summary = generateSummary();
        StringBuilder sb = new StringBuilder("Parking Summary: ");
        summary.forEach((key, value) -> sb.append(key).append("=").append(value).append("; "));
        return sb.toString();
    }
}
