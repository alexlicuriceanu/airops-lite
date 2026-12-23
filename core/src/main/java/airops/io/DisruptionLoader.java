package airops.io;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.network.DelayCause;
import airops.simulation.AirportClosure;
import airops.simulation.Disruption;
import airops.simulation.FlightDelay;
import airops.simulation.TechnicalFault;

/**
 * Loads the disruptions of a scenario. The target is a flight, an aircraft or an airport, depending on the type.
 * Times include their offset from UTC, such as {@code 2027-06-14T09:00+03:00}.
 */
final class DisruptionLoader extends CsvLoader<Disruption> {

    private final Airline airline;

    DisruptionLoader(Airline airline) {
        this.airline = airline;
    }

    @Override
    protected Disruption parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        String type = row.get("type");
        Instant time = row.get("time", OffsetDateTime::parse).toInstant();
        String target = row.get("target");
        Duration duration = Duration.ofMinutes(row.get("minutes", Long::valueOf));

        return switch (type) {
            case "FLIGHT_DELAY" -> {
                requireKnown(airline.schedule().findFlight(target), "flight", target);
                yield new FlightDelay(time, target, duration, row.get("cause", DelayCause::valueOf));
            }
            case "TECHNICAL_FAULT" -> {
                requireKnown(airline.findAircraft(target), "aircraft", target);
                yield new TechnicalFault(time, target, duration);
            }
            case "AIRPORT_CLOSURE" -> {
                requireKnown(airline.findAirport(target), "airport", target);
                yield new AirportClosure(time, target, duration, row.get("cause", DelayCause::valueOf));
            }
            default -> throw new IllegalArgumentException("Unknown type of disruption: " + type);
        };
    }

    private static void requireKnown(Optional<?> entity, String entityName, String id) throws EntityNotFoundException {
        if (entity.isEmpty()) {
            throw new EntityNotFoundException(entityName, id);
        }
    }
}
