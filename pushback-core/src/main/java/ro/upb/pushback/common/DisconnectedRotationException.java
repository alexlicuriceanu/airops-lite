package ro.upb.pushback.common;

/**
 * A flight leaves from a different airport than the one where its aircraft last landed.
 */
public final class DisconnectedRotationException extends SchedulingException {

    private static final long serialVersionUID = 1L;

    public DisconnectedRotationException(String tailNumber, String flightNumber,
                                         String actualLocation, String departureAirport) {
        super("Aircraft %s is at %s, but flight %s leaves from %s"
                .formatted(tailNumber, actualLocation, flightNumber, departureAirport));
    }
}
