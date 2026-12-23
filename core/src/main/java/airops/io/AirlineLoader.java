package airops.io;

import java.io.IOException;
import java.nio.file.Path;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.common.Repository;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.network.Airport;
import airops.network.Schedule;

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
