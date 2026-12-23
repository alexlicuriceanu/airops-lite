# pushback-lite

[![Build](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml/badge.svg)](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml)

**pushback-lite** is an airline operations simulator and disruption recovery engine written in Java 21.

It runs the day of a fictional European airline based at Bucharest Otopeni (OTP): a fleet of aircraft, their crews and their passengers, replayed event by event. When a delay, a technical fault, bad weather or a sick crew member breaks the plan, it compares several ways to recover, picks the cheapest, and reports what the day cost, including passenger compensation under EU Regulation 261/2004.

> **Status:** milestone M7. The sample airline and its crew load from CSV files, scenarios such as morning fog, an aircraft fault or sick crew members are simulated event by event, and the recovery engine looks for the cheapest way out. Passengers are estimated from the seats sold; bookings and connections (M6) are not modelled yet.

## Planned features

- **Network and schedule:** airports, routes, flights and aircraft rotations, with turnaround checks
- **Fleet and maintenance:** aircraft types, flight hours and cycles, technical faults
- **Crew legality:** type ratings, duty-time limits and rest, checked by a chain of rules
- **Passengers:** connecting itineraries, missed connections, rebooking by loyalty tier
- **Simulation:** a discrete-event engine where a delay spreads through the day by itself
- **Recovery:** candidate recovery plans scored in parallel by one cost model
- **Reports:** on-time performance, delay causes, aircraft use and the cost of the day

## Requirements

- Java 21 or newer
- Maven 3.9 or newer

## Build and run

```bash
# compile, run the tests and check that line coverage is at least 75%
mvn verify

# print the schedule, a report on a recorded day and the result of every scenario, without and with recovery
java -cp core/target/classes airops.app.AirOpsApplication
```

The coverage report is written to `core/target/site/jacoco/index.html`.

## Project layout

```
pushback/
├── pom.xml                 parent: Java version, plugin versions, module list
├── .github/workflows/      build and test on every push
├── data/                   the sample airline, a recorded day and the scenarios to simulate
└── core/                   pure Java: the domain model, simulation, recovery and reports
```

| Package | Contents |
| --- | --- |
| `app` | Command-line entry point and command parsing |
| `airline` | The airline as a whole: its airports, fleet and schedule |
| `network` | Airports, routes, flights, rotations, the daily schedule and what happened to each flight |
| `fleet` | Aircraft types, the aircraft factory and maintenance tracking |
| `crew` | Pilots and cabin crew, and the chain of crew legality rules |
| `passengers` | Passengers, bookings, loyalty tiers and rebooking |
| `simulation` | The discrete-event simulation engine, its events and the event bus |
| `recovery` | Recovery strategies, recovery actions with undo, and the cost model |
| `compensation` | Passenger compensation policies |
| `report` | Operations reports and their exporters |
| `notification` | Asynchronous passenger notifications |
| `io` | CSV reading and the data loaders |
| `common` | The generic repository, identifiers and the exception hierarchy |

## Roadmap

- [x] M0: Project setup
- [x] M1: Domain model and data loading
- [x] M2: Operations reports
- [x] M4: Simulation engine and compensation
- [x] M5: Crew and legality
- [ ] M6: Passengers and connections (skipped for now)
- [x] M7: Recovery engine
- [ ] M8: Finish and publish

## License

[MIT](LICENSE)
