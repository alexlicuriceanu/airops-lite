# Sample data

A made-up airline, called Fictional Airline, based at Bucharest Otopeni (OTP), and its flights on 14 June 2027.

| File | Contents |
| --- | --- |
| `airports.csv` | The airports served. Names, time zones and coordinates are real, based on the [airportsdata](https://github.com/mborsetti/airportsdata) project (MIT License); the minimum connection times are illustrative. |
| `aircraft.csv` | The fleet: tail numbers and aircraft types. Invented. |
| `flights.csv` | The schedule. Invented. Departure and arrival are in the local time of their airport. |
| `outcomes.csv` | What happened to each flight on a bad day with morning fog at OTP: actual times and the main cause of each delay or cancellation. Invented. |
| `maintenance.csv` | How many hours and cycles each aircraft has flown since its last check. Invented. |
| `crew.csv` | The crew: roles, the aircraft types that pilots may fly, where everyone is in the morning and their last duty. Invented. |
| `roster.csv` | Who works on which flights. Crew members who are not listed are in reserve at OTP. Invented. |
| `scenarios/*.csv` | The disruptions of a simulated day, one file per scenario. The target is a flight, an aircraft, an airport or a crew member, and times include their offset from UTC. |

In a scenario, `time` says when a disruption begins and `minutes` how long it lasts:

- `AIRPORT_CLOSURE`: the airport closes at `time` and opens again `minutes` later.
- `TECHNICAL_FAULT`: the repair starts at `time` if the aircraft is on the ground, otherwise when it lands.
- `FLIGHT_DELAY`: the problem is known at `time`; the extra minutes count from the moment the flight is otherwise ready to leave.
- `CREW_SICKNESS`: the crew member falls ill at `time`; `minutes` stays empty.

The first line of each file names the columns.
