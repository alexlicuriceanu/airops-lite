package airops.io;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.Optional;

import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.Schedule;

/**
 * Loads what happened to each flight from {@code outcomes.csv}. Actual times are in the local time of their airport;
 * a cancelled flight has no times, and a flight that was not late has no cause.
 */
public final class OutcomeLoader extends CsvLoader<FlightOutcome> {

    private final Schedule schedule;

    public OutcomeLoader(Schedule schedule) {
        this.schedule = schedule;
    }

    @Override
    protected FlightOutcome parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        String number = row.get("number");
        Flight flight = schedule.findFlight(number)
                .orElseThrow(() -> new EntityNotFoundException("flight", number));

        return switch (row.get("status")) {
            case "OPERATED" -> parseOperated(row, flight);
            case "CANCELLED" -> new CancelledFlight(flight, row.get("cause", DelayCause::valueOf));
            default -> throw new IllegalArgumentException("Unknown status: " + row.get("status"));
        };
    }

    private static OperatedFlight parseOperated(CsvRow row, Flight flight) throws DataFormatException {
        ZonedDateTime departure = row.get("actual_departure_local", LocalDateTime::parse).atZone(flight.origin().zone());
        ZonedDateTime arrival = row.get("actual_arrival_local", LocalDateTime::parse).atZone(flight.destination().zone());
        Optional<DelayCause> cause = row.has("cause")
                ? Optional.of(row.get("cause", DelayCause::valueOf))
                : Optional.empty();
        return new OperatedFlight(flight, departure, arrival, cause);
    }
}
