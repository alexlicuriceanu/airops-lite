# pushback-lite

[![Build](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml/badge.svg)](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml)
![Coverage: at least 85% enforced](https://img.shields.io/badge/line%20coverage-%E2%89%A5%2085%25%20enforced-brightgreen)
![Java 21](https://img.shields.io/badge/Java-21-blue)

**pushback-lite** is an airline operations simulator and disruption recovery engine, written in Java 21 without any libraries besides JUnit.

It plays one day of a fictional European airline based at Bucharest Otopeni (OTP), event by event: 74 flights, 12 aircraft and 156 crew members. When a technical fault, bad weather or a sick crew member breaks the plan, it tries out many ways to recover, carries out the cheapest, and reports what the day cost, including passenger compensation under EU Regulation 261/2004.

## What it looks like

One aircraft breaks down in London and needs five hours of repair:

```text
$ java -cp core/target/classes airops.app.AirOpsApplication disrupt aircraft_fault
pushback-lite: airline operations simulator and disruption recovery engine

Simulated scenario: aircraft fault
  ! YR-PBD needs a repair of 300 min
  On time: 69 of 74 flights (93.2%)
  Delay, airline: 250 min
  Delay, late incoming aircraft: 900 min
  Average duty: cabin crew 9 h 06 min, captain 9 h 02 min, first officer 9 h 02 min
  Crew over their duty limit: 6
    longest: Cabin crew Ana Costache (CC017), 13 h 40 min instead of 12 h 00 min
  Owed to passengers: EUR 201,600 for 5 flights
    EU261: EUR 201,600
  Recovery (plans compared: 29):
    09:00 cancel PBK129 OTP-FCO, cancel PBK130 FCO-OTP, saves EUR 85,800
  On time with recovery: 71 of 74 flights, 2 cancelled
  Cost in EUR                   without         with
    Passenger delay              55,200       12,000
    Compensation                201,600      129,600
    Cancellations                     0       27,000
    Passenger care                    0       14,400
    Crew overtime                12,000            0
    Reserve crew                      0            0
    Total                       268,800      183,000
  Passengers notified: 432 on 3 flights
    "Your flight PBK128 to Bucharest leaves at 12:00 instead of 07:50. You may be able to claim money: EU261."
    "Your flight PBK129 to Rome is cancelled. You may be able to claim money: EU261."
```

Results on the sample scenarios:

| Scenario | Cost without recovery | Cost with recovery | Saved | Plans compared |
| --- | ---: | ---: | ---: | ---: |
| Aircraft fault | €268,800 | €183,000 | 32% | 29 |
| Bad day | €743,547 | €543,347 | 27% | 533 |
| Crew sickness | €430,193 | €301,740 | 30% | 107 |
| Morning fog | €227,427 | €216,627 | 5% | 378 |

## Features

- **Network and schedule:** airports, routes, flights and aircraft rotations, with turnaround checks
- **Simulation:** a discrete-event engine in which a delay spreads through the day by itself
- **Fleet and maintenance:** aircraft types, flight hours and cycles, regular checks, technical faults
- **Crew legality:** type ratings, duty limits and rest, checked by a chain of rules; reserves replace sick crew members
- **Compensation:** EU261 and US DOT rules as separate policies
- **Recovery:** aircraft swaps, cancellations, reserve crew and early announcements, compared in parallel by one cost model
- **Reports:** on-time performance, delay causes, aircraft use, crew hours and compensation, exported as text or CSV
- **Notifications:** messages to passengers, delivered in the background by worker threads

## Build and run

You need Java 21 or newer and Maven 3.9 or newer.

```bash
# compile, run the tests and check that line coverage is at least 85%
mvn verify

# run everything on the sample airline
java -cp core/target/classes airops.app.AirOpsApplication
```

The coverage report is written to `core/target/site/jacoco/index.html`.

| Command | What it does |
| --- | --- |
| `all` | Everything below except `export`; this is the default |
| `schedule` | Shows the flights of each aircraft |
| `report` | Shows how a recorded day went |
| `simulate [scenario]` | Plays one scenario, or all of them, and accepts every delay |
| `disrupt [scenario]` | Plays one scenario, or all of them, and recovers from it |
| `export <text\|csv> <file> [scenario]` | Writes the report on the recorded day, or on a scenario after recovery, to a file |
| `help` | Shows the commands |

The scenarios are `aircraft_fault`, `bad_day`, `crew_sickness`, `morning_fog` and `normal_day`. Add `--data <folder>` to use another data folder; [data/README.md](data/README.md) describes the files.

```text
$ java -cp core/target/classes airops.app.AirOpsApplication export csv report.csv bad_day
pushback-lite: airline operations simulator and disruption recovery engine
Report written to report.csv
```

The file starts like this:

```csv
table,row,column,value
Flights,Scheduled,value,74
Flights,Operated,value,74
Flights,Cancelled,value,0
Flights,Less than 15 min late,value,24
Flights,"On time, percent",value,32.4
```

## How it works

```mermaid
flowchart LR
    csv[CSV files] --> io[io: loaders] --> airline[airline, network, fleet, crew]
    airline --> plan[OperationsPlan]
    plan --> sim[SimulationEngine]
    scenario[Scenario] --> sim
    sim --> result[SimulationResult]
    result --> cost[CostModel]
    result --> strategies[Recovery strategies]
    strategies -- candidate plans --> scorer[ParallelScorer]
    scorer -- try, simulate, undo --> sim
    cost --> scorer
    scorer -- cheapest plan --> plan
    result --> reports[Reports: text, CSV]
    result --> notices[NotificationService]
```

| Package | Contents |
| --- | --- |
| `app` | The command line |
| `airline` | The airline as a whole: its airports, fleet and schedule |
| `network` | Airports, routes, flights, rotations, the daily schedule and what happened to each flight |
| `fleet` | Aircraft types, the aircraft factory and maintenance tracking |
| `crew` | Pilots and cabin crew, their duties, and the chain of legality rules |
| `simulation` | The simulation engine, its events, the event bus and the plan of the day |
| `recovery` | Recovery strategies, recovery actions with undo, and the cost model |
| `compensation` | Passenger compensation policies |
| `report` | Operations reports and their exporters |
| `notification` | Messages to passengers, sent in the background |
| `io` | CSV reading and the data loaders |
| `common` | The generic repository, identifiers and the exception hierarchy |

## Design decisions

- **Time comes only from events.** The simulation takes events from a `PriorityQueue` in order of time, so a whole day takes milliseconds and always gives the same result.
- **Recovery cannot see the future.** The engine only knows the disruptions that have already happened, like a real operations center.
- **Trying a plan leaves no trace.** Each recovery action returns its own undo operation. A plan is applied, simulated, priced and undone.
- **Threads share nothing that changes.** Each one works on its own copy of the plan. A test checks that parallel and sequential scoring take the same decisions.
- **Sealed types instead of flags.** Flights, events, outcomes, crew members and recovery actions are sealed hierarchies, so the compiler reports a `switch` that forgets a case.
- **Streams for reports, collections for everything else.** Reports describe what they want to know; the simulation changes state step by step, which is clearer with loops.

## Assumptions

The airline, its schedule, its crew and the scenarios are invented. These parts are simplified:

- 80% of the seats are sold. Individual bookings and connections are not modelled.
- Duty limits and rest follow the EU rules (ORO.FTL.205 and 235), without their extensions and exceptions.
- A flight with several causes of delay is judged by the main one, which decides whether the airline owes compensation.
- The costs of a cancellation and of passenger time are rounded from the [EUROCONTROL Standard Inputs](https://ansperformance.eu/economics/cba/standard-inputs/latest/chapters/cancellation_cost.html). The costs of passenger care, crew overtime and reserves are estimates.
- Notifications are not really sent; the application counts who would get one and shows examples.

This project was made for an Advanced Java course. It is not meant for real operations or legal advice.

## License

[MIT](LICENSE)
