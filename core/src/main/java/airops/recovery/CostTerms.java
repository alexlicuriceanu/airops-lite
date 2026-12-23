package airops.recovery;

import java.time.Duration;
import java.util.function.ToIntFunction;

import airops.compensation.Claim;
import airops.compensation.CompensationCalculator;
import airops.crew.Duty;
import airops.crew.Roster;
import airops.fleet.Aircraft;
import airops.fleet.NarrowBody;
import airops.fleet.Turboprop;
import airops.fleet.WideBody;
import airops.network.CancelledFlight;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.report.CrewReport;
import airops.report.DutyTime;
import airops.simulation.SimulationResult;

/**
 * The cost terms of an airline.
 */
public final class CostTerms {

    private CostTerms() {
        // static methods only
    }

    /**
     * The minutes by which passengers arrive late, added up. Those of cancelled flights are not counted here.
     */
    public static CostTerm passengerDelayMinutes(ToIntFunction<Flight> passengerCount) {
        return result -> {
            long minutes = 0;
            for (FlightOutcome outcome : result.day().outcomes()) {
                if (outcome instanceof OperatedFlight operated && operated.arrivalDelay().isPositive()) {
                    minutes += operated.arrivalDelay().toMinutes() * passengerCount.applyAsInt(operated.flight());
                }
            }
            return minutes;
        };
    }

    /**
     * What the airline owes its passengers, in euros.
     */
    public static CostTerm compensationEuros(CompensationCalculator calculator) {
        return result -> {
            long euros = 0;
            for (Claim claim : calculator.claimsFor(result.day())) {
                euros += claim.amountEuros();
            }
            return euros;
        };
    }

    /**
     * How many passengers were booked on flights that were cancelled.
     */
    public static CostTerm cancelledPassengers(ToIntFunction<Flight> passengerCount) {
        return result -> {
            long passengers = 0;
            for (FlightOutcome outcome : result.day().outcomes()) {
                if (outcome instanceof CancelledFlight cancelled) {
                    passengers += passengerCount.applyAsInt(cancelled.flight());
                }
            }
            return passengers;
        };
    }

    /**
     * What cancelled flights cost in euros, apart from the care and compensation of passengers.
     */
    public static long cancellationEuros(SimulationResult result) {
        long euros = 0;
        for (FlightOutcome outcome : result.day().outcomes()) {
            if (outcome instanceof CancelledFlight cancelled) {
                Aircraft aircraft = cancelled.flight().aircraft();
                euros += (long) aircraft.spec().seats() * cancellationEurosPerSeat(aircraft);
            }
        }
        return euros;
    }

    /**
     * Rounded from the EUROCONTROL Standard Inputs for Economic Analyses, edition 10, chapter 14 (2022 prices).
     */
    private static int cancellationEurosPerSeat(Aircraft aircraft) {
        return switch (aircraft) {
            case Turboprop turboprop -> 75;
            case NarrowBody narrowBody -> 75;
            case WideBody wideBody -> 165;
        };
    }

    /**
     * The minutes that crew members work beyond their limit, added up.
     */
    public static long crewOvertimeMinutes(SimulationResult result) {
        Duration overtime = Duration.ZERO;
        for (DutyTime duty : new CrewReport(result.duties(), result.day()).overLimit()) {
            overtime = overtime.plus(duty.actual()).minus(duty.limit());
        }
        return overtime.toMinutes();
    }

    /**
     * How many crew members were called in who were not on the roster.
     */
    public static CostTerm reservesCalled(Roster roster) {
        return result -> {
            long reserves = 0;
            for (Duty duty : result.duties()) {
                if (roster.findDuty(duty.crewMember().id()).isEmpty()) {
                    reserves++;
                }
            }
            return reserves;
        };
    }
}
