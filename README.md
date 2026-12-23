# pushback-lite

[![Build](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml/badge.svg)](https://github.com/alexlicuriceanu/pushback/actions/workflows/build.yml)
![Coverage: at least 85% enforced](https://img.shields.io/badge/line%20coverage-%E2%89%A5%2085%25%20enforced-brightgreen)
![Java 21](https://img.shields.io/badge/Java-21-blue)

**pushback-lite** is an airline operations simulator and disruption recovery engine, written in Java 21 without any libraries besides JUnit.

It plays one day of a fictional European airline based at Bucharest Otopeni (OTP), event by event: 50 flights, 12 aircraft and 142 crew members. When a technical fault, bad weather or a sick crew member breaks the plan, it tries out many ways to recover, carries out the cheapest, and reports what the day cost, including passenger compensation under EU Regulation 261/2004.

## What it looks like

One aircraft breaks down in London and needs five hours of repair. Another one has a break at midday and takes over its trip to Rome:

```text
$ java -cp core/target/classes airops.app.AirOpsApplication disrupt aircraft_fault
pushback-lite: airline operations simulator and disruption recovery engine

================================================================================
Scenario: aircraft fault
================================================================================

Disruption (Bucharest time)
  09:30  YR-AAD breaks down; the repair lasts until 14:30 (300 min)

Resolution (plans compared: 35)
  09:30  YR-AAG takes over FA119 OTP-FCO, FA120 FCO-OTP from YR-AAD
         saves EUR 192,240

Result
                                Without recovery     With recovery
  Flights on time                       45 of 50          49 of 50
  Flights cancelled                            0                 0
  Flights owed compensation                    5                 1
  Crew over their duty limit                  12                 6

  Delay, all flights added up
    Airline                           4 h 30 min        4 h 30 min
    Late incoming aircraft           14 h 15 min        0 h 00 min
    Total                            18 h 45 min        4 h 30 min

  Cost in EUR
    Passenger delay                       54,000            12,960
    Compensation                         201,600            57,600
    Crew overtime                         10,800             3,600
    Total                                266,400            74,160
```

Results on the sample scenarios:

| Scenario | Cost without recovery | Cost with recovery | Saved | Plans compared |
| --- | ---: | ---: | ---: | ---: |
| Aircraft fault | €266,400 | €74,160 | 72% | 35 |
| Bad day | €500,853 | €420,913 | 16% | 302 |
| Crew sickness | €75,500 | €75,500 | 0% | 51 |
| Morning fog | €101,207 | €93,767 | 7% | 111 |

## Features

- **Network and schedule:** airports, routes, flights and aircraft rotations, with turnaround checks
- **Simulation:** a discrete-event engine in which a delay spreads through the day by itself
- **Fleet and maintenance:** aircraft types, flight hours and cycles, regular checks, technical faults
- **Crew legality:** type ratings, duty limits and rest, checked by a chain of rules; reserves replace sick crew members
- **Compensation:** EU261 and US DOT rules as separate policies
- **Recovery:** free aircraft that take over flights, aircraft swaps, cancellations, reserve crew and early announcements, compared in parallel by one cost model
- **Reports:** on-time performance, delay causes, aircraft use, crew hours and compensation, exported as text or CSV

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
| `all` | Shows the schedule, and every scenario with its full report; this is the default |
| `schedule` | Shows the flights of each aircraft |
| `report [scenario]` | Shows the full report on one scenario after recovery, or on all of them; `report recorded_day` shows a past day that is read from a file instead of simulated |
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
Flights,Scheduled,value,50
Flights,Operated,value,50
Flights,Cancelled,value,0
Flights,Less than 15 min late,value,25
Flights,"On time, percent",value,50.0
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
- The schedule has time to spare, as real ones do: at least 10 minutes more than needed at every stop, and a break at midday for most aircraft. See [data/README.md](data/README.md).
- No aircraft is kept on standby, and none is flown empty to another airport.
- How long passengers of a cancelled flight wait for another one is not counted.
- The costs of a cancellation and of passenger time are rounded from the [EUROCONTROL Standard Inputs](https://ansperformance.eu/economics/cba/standard-inputs/latest/chapters/cancellation_cost.html). The costs of passenger care, crew overtime and reserves are estimates.

This project was made for an Advanced Java course. It is not meant for real operations or legal advice.

## License

[MIT](LICENSE)
