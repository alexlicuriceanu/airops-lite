package airops.report;

import java.time.Duration;

import airops.crew.CrewMember;

/**
 * How long a crew member was really on duty, from reporting until the last flight reached the gate.
 */
public record DutyTime(CrewMember crewMember, Duration actual, Duration limit) {

    public boolean isOverLimit() {
        return actual.compareTo(limit) > 0;
    }
}
