package airops.app;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

import airops.network.Flight;
import airops.network.Schedule;

/**
 * Estimates how many passengers are booked on a flight from the seats of the aircraft it was planned with, because
 * bookings are not modelled. A change of aircraft does not change the number of passengers.
 */
final class PassengerEstimate implements ToIntFunction<Flight> {

    private static final int PERCENT_OF_SEATS_SOLD = 80;

    private final Map<String, Integer> passengersByFlight = new HashMap<>();

    PassengerEstimate(Schedule schedule) {
        for (Flight flight : schedule.flights()) {
            passengersByFlight.put(flight.number(), flight.aircraft().spec().seats() * PERCENT_OF_SEATS_SOLD / 100);
        }
    }

    @Override
    public int applyAsInt(Flight flight) {
        return passengersByFlight.get(flight.number());
    }
}
