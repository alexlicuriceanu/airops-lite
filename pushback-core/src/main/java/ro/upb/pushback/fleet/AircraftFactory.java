package ro.upb.pushback.fleet;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Creates aircraft from a type code, by copying the template kept for that type.
 * <p>
 * The seats, costs and fuel figures of the templates are rounded, illustrative values.
 */
public final class AircraftFactory {

    private static final String TEMPLATE_TAIL_NUMBER = "TEMPLATE";

    private final Map<String, Aircraft> templates = new TreeMap<>();

    public AircraftFactory() {
        addTemplate(new RegionalJet(TEMPLATE_TAIL_NUMBER, new AircraftSpec("E195", 120, 3_200, 1_900)));
        addTemplate(new NarrowBody(TEMPLATE_TAIL_NUMBER, new AircraftSpec("A320", 180, 4_500, 2_500)));
        addTemplate(new NarrowBody(TEMPLATE_TAIL_NUMBER, new AircraftSpec("B737", 186, 4_600, 2_600)));
        addTemplate(new WideBody(TEMPLATE_TAIL_NUMBER, new AircraftSpec("A330", 290, 9_500, 5_700)));
        addTemplate(new WideBody(TEMPLATE_TAIL_NUMBER, new AircraftSpec("B787", 280, 8_800, 5_000)));
    }

    private void addTemplate(Aircraft template) {
        templates.put(template.spec().typeCode(), template);
    }

    /**
     * @throws IllegalArgumentException if there is no template for the type code
     */
    public Aircraft create(String typeCode, String tailNumber) {
        Aircraft template = templates.get(typeCode);
        if (template == null) {
            throw new IllegalArgumentException("Unknown aircraft type: " + typeCode + ", expected one of " + typeCodes());
        }
        return template.copyAs(tailNumber);
    }

    public Set<String> typeCodes() {
        return Collections.unmodifiableSet(templates.keySet());
    }
}
