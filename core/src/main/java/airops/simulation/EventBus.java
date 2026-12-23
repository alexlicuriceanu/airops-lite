package airops.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Passes simulation events on to the listeners interested in them, so that the simulation does not need to know them.
 */
public final class EventBus {

    private final List<Consumer<OpsEvent>> listeners = new ArrayList<>();

    /**
     * Calls the listener for every event of the given type, such as
     * {@code bus.subscribe(FlightHeld.class, held -> System.out.println(held.flight()))}.
     */
    public <E extends OpsEvent> void subscribe(Class<E> type, Consumer<? super E> listener) {
        listeners.add(event -> {
            if (type.isInstance(event)) {
                listener.accept(type.cast(event));
            }
        });
    }

    public void publish(OpsEvent event) {
        listeners.forEach(listener -> listener.accept(event));
    }
}
