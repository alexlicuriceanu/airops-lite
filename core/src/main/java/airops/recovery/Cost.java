package airops.recovery;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a day costs, in euros.
 *
 * @param eurosByTerm the cost of each term, in the order of the cost model
 */
public record Cost(Map<String, Long> eurosByTerm) {

    public Cost {
        eurosByTerm = Collections.unmodifiableMap(new LinkedHashMap<>(eurosByTerm));
    }

    public long totalEuros() {
        long total = 0;
        for (long euros : eurosByTerm.values()) {
            total += euros;
        }
        return total;
    }
}
