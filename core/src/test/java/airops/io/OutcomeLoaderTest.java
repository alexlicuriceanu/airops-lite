package airops.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.common.DataFormatException;
import airops.common.OperationsException;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.Schedule;

class OutcomeLoaderTest {

    private static final Flight OUT = flight("T1", OTP, "06:00", LHR, "07:30", A320);
    private static final Flight BACK = flight("T2", LHR, "08:30", OTP, "13:30", A320);

    @TempDir
    private Path folder;

    @Test
    void loadsEveryKindOfOutcome() throws IOException, OperationsException {
        assertEquals(List.of(operated(OUT, "06:10", "07:45", DelayCause.WEATHER)),
                load("T1,OPERATED,2027-06-14T06:10,2027-06-14T07:45,WEATHER"));
        assertEquals(List.of(operated(OUT, "06:00", "07:20", null)),
                load("T1,OPERATED,2027-06-14T06:00,2027-06-14T07:20,"));
        assertEquals(List.of(new CancelledFlight(BACK, DelayCause.AIRLINE)),
                load("T2,CANCELLED,,,AIRLINE"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "T9,CANCELLED,,,AIRLINE | Unknown flight: T9",
        "T1,DIVERTED,,,AIRLINE | Unknown status: DIVERTED",
        "T1,CANCELLED,,, | the value of cause is missing",
        "T1,CANCELLED,,,ALIENS | invalid value for cause: ALIENS",
        "T1,OPERATED,,2027-06-14T07:30, | the value of actual_departure_local is missing",
        "T1,OPERATED,2027-06-14T06:00,2027-06-14T07:45, | Flight T1 arrived late, but has no delay cause"
    })
    void pointsToTheLineWithInvalidData(String line, String expectedProblem) {
        DataFormatException e = assertThrows(DataFormatException.class, () -> load(line));

        assertEquals("outcomes.csv, line 2: " + expectedProblem, e.getMessage());
    }

    private List<FlightOutcome> load(String line) throws IOException, OperationsException {
        Path file = Files.writeString(folder.resolve("outcomes.csv"),
                "number,status,actual_departure_local,actual_arrival_local,cause\n" + line + "\n");
        return new OutcomeLoader(Schedule.of(List.of(OUT, BACK))).load(file);
    }
}
