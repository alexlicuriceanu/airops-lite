# Sample data

A made-up airline, called Fictional Airline, based at Bucharest Otopeni (OTP), and its flights on 14 June 2027.

| File | Contents |
| --- | --- |
| `airports.csv` | The airports served. Names, time zones and coordinates are real, based on the [airportsdata](https://github.com/mborsetti/airportsdata) project (MIT License); the minimum connection times are illustrative. |
| `aircraft.csv` | The fleet: tail numbers and aircraft types. Invented. |
| `flights.csv` | The schedule. Invented. Departure and arrival are in the local time of their airport. |
| `outcomes.csv` | What happened to each flight on a bad day with morning fog at OTP: actual times and the main cause of each delay or cancellation. Invented. |
| `maintenance.csv` | How many hours and cycles each aircraft has flown since its last check. Invented. |
| `scenarios/*.csv` | The disruptions of a simulated day, one file per scenario. The target is a flight, an aircraft or an airport, and times include their offset from UTC. |

The first line of each file names the columns.
