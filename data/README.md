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

The schedule is invented, but planned like a real one, with time to absorb delays:

- Every stop is at least 10 minutes longer than the aircraft needs, and most stops at OTP are an hour or more.
- Nine of the ten aircraft on short and medium routes have a break of two to seven hours around midday, when fewer people travel. A delay from the morning ends there, and the aircraft can help out if another one breaks down.
- Short-haul aircraft spend the night at OTP, so every day starts fresh.
- The A320s and B737s fly 10.3 hours a day on average, close to the 10.5 hours of the A320-200s of UK airlines in the summer of 2026 ([UK CAA, table 8.1, September 2026](https://www.caa.co.uk/Documents/Download/26877/c1d15671-9d8e-4f84-862c-06fa1e7cf0e1/4916)).

In a scenario, `time` says when a disruption begins and `minutes` how long it lasts:

- `AIRPORT_CLOSURE`: the airport closes at `time` and opens again `minutes` later.
- `TECHNICAL_FAULT`: the repair starts at `time` if the aircraft is on the ground, otherwise when it lands.
- `FLIGHT_DELAY`: the problem is known at `time`; the extra minutes count from the moment the flight is otherwise ready to leave.
- `CREW_SICKNESS`: the crew member falls ill at `time`; `minutes` stays empty.

The first line of each file names the columns.
