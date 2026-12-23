package airops.io;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.crew.CrewPlan;
import airops.network.DelayCause;
import airops.simulation.AirportClosure;
import airops.simulation.CrewSickness;
import airops.simulation.Disruption;
import airops.simulation.FlightDelay;
import airops.simulation.TechnicalFault;

/**
 * Loads the disruptions of a scenario. The target is a flight, an aircraft, an airport or a crew member, depending
 * on the type. Times include their offset from UTC, such as {@code 2027-06-14T09:00+03:00}.
 */
final class DisruptionLoader extends CsvLoader<Disruption> {

    private final Airline airline;
    private final CrewPlan crewPlan;

    DisruptionLoader(Airline airline, CrewPlan crewPlan) {
        this.airline = airline;
        this.crewPlan = crewPlan;
    }

    @Override
    protected Disruption parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        String type = row.get("type");
        Instant time = row.get("time", OffsetDateTime::parse).toInstant();
        String target = row.get("target");

        return switch (type) {
            case "FLIGHT_DELAY" -> {
                requireKnown(airline.schedule().findFlight(target), "flight", target);
                yield new FlightDelay(time, target, minutes(row), row.get("cause", DelayCause::valueOf));
            }
            case "TECHNICAL_FAULT" -> {
                requireKnown(airline.findAircraft(target), "aircraft", target);
                yield new TechnicalFault(time, target, minutes(row));
            }
            case "AIRPORT_CLOSURE" -> {
                requireKnown(airline.findAirport(target), "airport", target);
                yield new AirportClosure(time, target, minutes(row), row.get("cause", DelayCause::valueOf));
            }
            case "CREW_SICKNESS" -> {
                requireKnown(crewPlan.findCrewMember(target), "crew member", target);
                yield new CrewSickness(time, target);
            }
            default -> throw new IllegalArgumentException("Unknown type of disruption: " + type);
        };
    }

    private static Duration minutes(CsvRow row) throws DataFormatException {
        return Duration.ofMinutes(row.get("minutes", Long::valueOf));
    }

    private static void requireKnown(Optional<?> entity, String entityName, String id) throws EntityNotFoundException {
        if (entity.isEmpty()) {
            throw new EntityNotFoundException(entityName, id);
        }
    }
}
