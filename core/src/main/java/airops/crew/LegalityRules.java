package airops.crew;

import java.time.Duration;

import airops.common.CrewLocationException;
import airops.common.DutyLimitExceededException;
import airops.common.InsufficientRestException;
import airops.common.TypeRatingException;
import airops.network.Airport;
import airops.network.Flight;
import airops.network.LongHaul;

/**
 * The rules for crew duties. The limits on duty and rest follow the EU rules on flight time (ORO.FTL), without
 * their extensions and exceptions.
 */
public final class LegalityRules {

    private static final Duration MINIMUM_REST_AT_HOME = Duration.ofHours(12);
    private static final Duration MINIMUM_REST_AWAY = Duration.ofHours(10);

    private LegalityRules() {
        // static methods only
    }

    /**
     * Every rule for a planned duty.
     */
    public static LegalityRule forPlannedDuty() {
        return forReserve().andThen(LegalityRules::checkLocation);
    }

    /**
     * The rules for a crew member called in from reserve, who can be sent to where the flight leaves from.
     */
    public static LegalityRule forReserve() {
        LegalityRule typeRating = LegalityRules::checkTypeRating;
        return typeRating.andThen(LegalityRules::checkRest).andThen(LegalityRules::checkDutyLength);
    }

    static void checkTypeRating(Duty duty) throws TypeRatingException {
        for (Flight flight : duty.flights()) {
            if (!duty.crewMember().isQualifiedFor(flight.aircraft())) {
                throw new TypeRatingException("%s has no type rating for flight %s on %s"
                        .formatted(duty.crewMember(), flight.number(), flight.aircraft()));
            }
        }
    }

    /**
     * The rest must be at least as long as the duty before it, and never shorter than the minimum.
     */
    static void checkRest(Duty duty) throws InsufficientRestException {
        CrewProfile profile = duty.crewMember().profile();
        Duration minimum = profile.isAtHomeBase() ? MINIMUM_REST_AT_HOME : MINIMUM_REST_AWAY;
        Duration lastDuty = profile.lastDuty().length();
        Duration required = lastDuty.compareTo(minimum) > 0 ? lastDuty : minimum;

        Duration rest = Duration.between(profile.lastDuty().end(), duty.reportTime());
        if (rest.compareTo(required) < 0) {
            throw new InsufficientRestException("%s has %s of rest before flight %s, but needs %s".formatted(
                    duty.crewMember(), format(rest), duty.firstFlight().number(), format(required)));
        }
    }

    static void checkDutyLength(Duty duty) throws DutyLimitExceededException {
        if (duty.plannedLength().compareTo(duty.maximumLength()) > 0) {
            throw new DutyLimitExceededException("%s would be on duty for %s, but the limit is %s".formatted(
                    duty.crewMember(), format(duty.plannedLength()), format(duty.maximumLength())));
        }
    }

    /**
     * The crew member must be where each flight leaves from, and end the day at the home base. Only a long-haul
     * flight may end elsewhere, because the crew then rests there before flying back.
     */
    static void checkLocation(Duty duty) throws CrewLocationException {
        Airport location = duty.crewMember().profile().location();
        for (Flight flight : duty.flights()) {
            if (!flight.origin().equals(location)) {
                throw new CrewLocationException("%s is at %s, but flight %s leaves from %s".formatted(
                        duty.crewMember(), location.code(), flight.number(), flight.origin().code()));
            }
            location = flight.destination();
        }
        if (!location.equals(duty.crewMember().profile().homeBase()) && !(duty.lastFlight() instanceof LongHaul)) {
            throw new CrewLocationException("%s would end the day at %s instead of the home base"
                    .formatted(duty.crewMember(), location.code()));
        }
    }

    private static String format(Duration duration) {
        return "%d h %02d min".formatted(duration.toHours(), duration.toMinutesPart());
    }
}
