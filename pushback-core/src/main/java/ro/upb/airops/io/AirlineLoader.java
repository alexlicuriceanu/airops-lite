package ro.upb.airops.io;

import java.io.IOException;
import java.nio.file.Path;

import ro.upb.airops.airline.Airline;
import ro.upb.airops.common.OperationsException;
import ro.upb.airops.common.Repository;
import ro.upb.airops.fleet.Aircraft;
import ro.upb.airops.fleet.AircraftFactory;
import ro.upb.airops.network.Airport;
import ro.upb.airops.network.Schedule;

/**
 * Loads a whole airline from a folder with {@code airports.csv}, {@code aircraft.csv} and {@code flights.csv}.
 */
public final class AirlineLoader {

    /**
     * @throws IOException         if a file cannot be read
     * @throws OperationsException if a file has invalid data, or the schedule cannot be flown
     */
    public Airline load(String airlineName, Path folder) throws IOException, OperationsException {
        Repository<String, Airport> airports = new Repository<>("airport");
        airports.addAll(new AirportLoader().load(folder.resolve("airports.csv")));

        Repository<String, Aircraft> fleet = new Repository<>("aircraft");
        fleet.addAll(new AircraftLoader(new AircraftFactory()).load(folder.resolve("aircraft.csv")));

        Schedule schedule = Schedule.of(new FlightLoader(airports, fleet).load(folder.resolve("flights.csv")));
        return new Airline(airlineName, airports, fleet, schedule);
    }
}
