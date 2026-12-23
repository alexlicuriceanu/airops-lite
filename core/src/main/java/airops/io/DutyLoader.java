package airops.io;

import java.util.ArrayList;
import java.util.List;

import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.common.Repository;
import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.network.Flight;
import airops.network.Schedule;

/**
 * Loads the duties from {@code roster.csv}. The flights of a duty are separated by spaces.
 */
public final class DutyLoader extends CsvLoader<Duty> {

    private final Schedule schedule;
    private final Repository<String, CrewMember> crew;

    public DutyLoader(Schedule schedule, Repository<String, CrewMember> crew) {
        this.schedule = schedule;
        this.crew = crew;
    }

    @Override
    protected Duty parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        List<Flight> flights = new ArrayList<>();
        for (String number : row.get("flights").split(" +")) {
            flights.add(schedule.findFlight(number).orElseThrow(() -> new EntityNotFoundException("flight", number)));
        }
        return new Duty(crew.require(row.get("crew_id")), flights);
    }
}
