package ro.upb.pushback.io;

import java.time.LocalDateTime;

import ro.upb.pushback.common.DataFormatException;
import ro.upb.pushback.common.EntityNotFoundException;
import ro.upb.pushback.common.Repository;
import ro.upb.pushback.fleet.Aircraft;
import ro.upb.pushback.network.Airport;
import ro.upb.pushback.network.Flight;

/**
 * Loads flights from {@code flights.csv}. Departure and arrival are written in the local time of their airport.
 */
public final class FlightLoader extends CsvLoader<Flight> {

    private final Repository<String, Airport> airports;
    private final Repository<String, Aircraft> fleet;

    public FlightLoader(Repository<String, Airport> airports, Repository<String, Aircraft> fleet) {
        this.airports = airports;
        this.fleet = fleet;
    }

    @Override
    protected Flight parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        Airport origin = airports.require(row.get("origin"));
        Airport destination = airports.require(row.get("destination"));
        return Flight.builder(row.get("number"))
                .route(origin, destination)
                .departingAt(row.get("departure_local", LocalDateTime::parse).atZone(origin.zone()))
                .arrivingAt(row.get("arrival_local", LocalDateTime::parse).atZone(destination.zone()))
                .operatedBy(fleet.require(row.get("tail_number")))
                .build();
    }
}
