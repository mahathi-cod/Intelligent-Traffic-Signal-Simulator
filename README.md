# Intelligent Traffic Signal Simulator (4-Way): Jayanagar 4th Block

**23BS5PCJAP Java Programming · AAT Mini-Project · Topic 12: Traffic Signal Management System (multithreading required)**

This Java application simulates traffic on a stylised part of **Jayanagar 4th Block, Bengaluru**: three Mains (9th, 11th, 13th) crossed by three Crosses (27th, 30th, 33rd). That makes nine signalised four-way junctions. Vehicles (cars, BMTC buses, autos, two-wheelers and ambulances) enter from the edges of the map, go straight or turn at random, and leave. There is no source or destination; it is purely a simulation. Traffic keeps to the **left**, as in India.

It has two front ends that share the same simulation core:

| Mode | How to run | What you get |
|---|---|---|
| **Console** (the mandatory interface) | `run.bat --console` | Menu-driven app: start/pause, junction status table and ASCII signal map, live watch, per-junction phase monitor, settings, ambulance, safety test, statistics, event log |
| **GUI** (optional) | `run.bat` | Swing window with a **bird's-eye isometric 3D view** and a **flat map view** with a traffic layer, plus a sidebar with controls, live stats, a junction table and an event log |

> The map is a *stylised* version of the area (correct road names, approximate layout). Landmarks: 4th Block Shopping Complex, Jayanagar 4th Block Park, BMTC Bus Stand, 11th Main Market and Sri Ganesha Temple. J5 (11th Main × 30th Cross) is the central landmark junction.

## Requirements & build

- JDK 17 or newer (tested with Temurin 21). No external libraries are needed.
- Windows: `build.bat`, then `run.bat` (`run.bat` builds automatically if needed).
- Git Bash / Linux / macOS: `sh build.sh`, then `sh run.sh [--console]`.
- Manual build: `javac -d out -sourcepath src src/com/jayanagar/traffic/Main.java`, then `java -cp out com.jayanagar.traffic.Main --console`.

### GUI controls
- **Start / Pause / Reset**; **Signal controller**: *Fixed-time* or *Adaptive* (switchable while the simulation runs).
- Sliders: simulation speed (0.5x–8x), arrival rate (vehicles/min), fixed-time green.
- **Ambulance**: dispatches an emergency vehicle. Every signal it approaches turns green for it.
- **Safety test**: tries to switch a junction straight to the conflicting green. The interlock rejects it and the rejection is shown in the event log.
- Bird's-eye view: drag to pan, scroll to zoom, double-click to reset. Map view: hover a junction for details.

## Package structure

```
src/com/jayanagar/traffic/
├── Main.java                      entry point (GUI or --console)
├── model/                         Direction, Axis, LightColor, VehicleType, BlockKind (enums)
│   │                              Road, Lane, Intersection, Block, RoadNetwork
│   └── vehicle/                   Vehicle (abstract) → MotorVehicle (abstract) →
│                                  Car, Bus, AutoRickshaw, Bike, EmergencyVehicle; VehicleFactory
├── signal/                        SignalController (interface), AbstractSignalController,
│                                  FixedTimeController → AdaptiveController, TrafficSignal, ControllerMode
├── sim/                           Simulation (facade), SimulationEngine, VehicleSpawner, SimClock,
│                                  SimulationConfig, Statistics, EventLog, VehicleSnapshot
├── exception/                     InvalidSignalStateException, SimulationConfigException, GridlockException
├── console/                       ConsoleApp
└── ui/                            MainFrame, IsometricView, MapView, ControlPanel, StatsPanel,
                                   HeaderBar, UiKit, Palette, CityScenery
```

## Java concepts used (mapping for the report)

| Unit | Requirement | Where it appears |
|---|---|---|
| 1 | ≥ 5 classes with constructors | 45+ classes, e.g. `Lane`, `Intersection`, `RoadNetwork`, `Vehicle`, `TrafficSignal`, `Simulation` |
| 1 | Constructor overloading | `Car()` / `Car(double)` (likewise for every vehicle); `Simulation()` / `Simulation(SimulationConfig)`; `SimulationConfig()` / copy constructor `SimulationConfig(SimulationConfig)` |
| 1 | Method overloading | `VehicleSpawner.spawn()`, `spawn(VehicleType)`, `spawn(VehicleType, Direction)`; `SimulationConfig.setGreenTime(double)` / `setGreenTime(String)` (also `setSpeed`, `setSpawnPerMinute`); `VehicleFactory.create(...)` |
| 1 | `this` | Constructor chaining `this(0.0)` in every vehicle and in `Simulation()`; field assignments throughout |
| 1 | `static` | `Vehicle.nextId` / `getTotalCreated()`, `Lane.nextId`, `Simulation.instances`, constants in `RoadNetwork` and `Lane`, `TrafficSignal.isLegalTransition`, `SimClock.format`, `VehicleFactory` |
| 2 | Inheritance ≥ 2 levels | `Vehicle` → `MotorVehicle` → `Car` / `Bus` / `AutoRickshaw` / `Bike` / `EmergencyVehicle` (3 levels); `AbstractSignalController` → `FixedTimeController` → `AdaptiveController` |
| 2 | Interface / abstract class | `SignalController` (interface, extends `Runnable`); abstract classes `Vehicle`, `MotorVehicle`, `AbstractSignalController` |
| 2 | Overriding & runtime polymorphism | `getLength()`, `getMaxSpeed()`, `getAcceleration()`, `hasPriority()`, `describe()` are overridden per vehicle. The engine only works with `Vehicle` references. `computeGreenTime()` / `shouldEndGreenEarly()` are overridden in `AdaptiveController`, and controllers are swapped at runtime through `SignalController` (`Simulation.setControllerMode`) |
| 3 | User-defined packages | `com.jayanagar.traffic.{model, model.vehicle, signal, sim, exception, console, ui}` |
| 3 | User-defined exceptions | `InvalidSignalStateException` (checked), `SimulationConfigException` (checked), `GridlockException` (unchecked) |
| 3 | `throw` / `throws` | `TrafficSignal.setPhase(...) throws InvalidSignalStateException`; `SimulationConfig.setGreenTime(...) throws SimulationConfigException`; `Lane.accept` and `VehicleSpawner.spawn` throw `GridlockException` |
| 3 | `try` / `catch` / `finally` | `AbstractSignalController.transition` (catches an interlock violation → forces ALL RED; `finally` counts the phase change); `SimulationEngine.transfer` (`finally` always removes the vehicle from its old lane); `Simulation.runSafetyInterlockTest`; `ConsoleApp.configure` / `run` (`finally` shuts down the threads); `ControlPanel.apply` |
| 4 | Multithreading | 9 signal-controller threads (one per junction) + `SimulationEngine` thread + `VehicleSpawner` thread, plus the Swing EDT / console thread |
| 4 | Synchronization | `synchronized` lane queues (`Lane`), signal state (`TrafficSignal`), counters (`Statistics`), the clock (`SimClock`), event log; `wait()`/`notifyAll()` in `SimClock.waitUntil` (controllers and the spawner wait for simulated time) and in `TrafficSignal.awaitChange` (console menu option 5); `volatile` flags and config |
| 5 (optional) | Enums, records, collections, lambdas, generics | `Direction`, `Axis`, `LightColor`, `VehicleType`, `Phase`, `ControllerMode`; `record VehicleSnapshot`; `EnumMap`, `LinkedList`, `ArrayDeque`, `CopyOnWriteArrayList`; Swing GUI |

## Class diagram (simplified)

```mermaid
classDiagram
    class Vehicle {<<abstract>> +getLength() +getMaxSpeed() +hasPriority() +advance(dt, obstacle)}
    class MotorVehicle {<<abstract>> -registration}
    Vehicle <|-- MotorVehicle
    MotorVehicle <|-- Car
    MotorVehicle <|-- Bus
    MotorVehicle <|-- AutoRickshaw
    MotorVehicle <|-- Bike
    MotorVehicle <|-- EmergencyVehicle

    class SignalController {<<interface>> +computeGreenTime(axis) +start() +stop()}
    class AbstractSignalController {<<abstract>> +run() #transition() #shouldEndGreenEarly()}
    SignalController <|.. AbstractSignalController
    AbstractSignalController <|-- FixedTimeController
    FixedTimeController <|-- AdaptiveController

    RoadNetwork "1" *-- "9" Intersection
    RoadNetwork "1" *-- "*" Lane
    Intersection "1" *-- "1" TrafficSignal
    Lane "1" o-- "*" Vehicle
    Simulation "1" *-- "1" RoadNetwork
    Simulation "1" *-- "1" SimulationEngine
    Simulation "1" *-- "1" VehicleSpawner
    Simulation "1" *-- "9" SignalController
    Simulation "1" *-- "1" SimClock
```

## How the simulation works

1. **Spawner thread**: generates arrivals with exponential gaps (a Poisson process) at the configured rate. If the entry lane is backed up, it throws and catches a `GridlockException` and counts a blocked entry.
2. **Engine thread** (every 25 ms × speed factor):
   - Each vehicle accelerates towards its top speed. It is limited by a safe stopping distance, `v = √(2·decel·gap)`, to the car ahead or to the stop line.
   - At the stop line it may enter only if its light is **green** (or **amber** and it is too close to stop) **and** there is room beyond the junction ("don't block the box"). Ambulances ignore red but still need room.
   - When a vehicle reaches the end of a lane it moves to the next lane it chose (68% straight, 16% left, 16% right) or leaves the map. Turns are drawn along a Bézier curve.
   - A vehicle stuck in a junction box for over 60 s raises a `GridlockException` and is "towed".
   - The engine works out how many vehicles are in each junction box and which approaches have an ambulance coming, then advances the `SimClock`, which calls `notifyAll()` to wake the waiting threads.
3. **Signal-controller threads**, one per junction, run the cycle **GREEN → AMBER (3 s) → ALL RED (≥ 2 s, until the box is clear) → other axis**:
   - *Fixed-time*: the same green time for every axis.
   - *Adaptive*: green = 8 s + 2.2 s × queued vehicles (capped at 45 s). The green ends early ("gaps out") when its own axis is empty and the other axis has vehicles waiting.
   - *Ambulance priority (green corridor)*: an ambulance alerts its junction from 260 m away, and the next junction on its route as well. A conflicting green is cut immediately with a shortened 2 s amber and 1 s all-red. A green on the ambulance's axis is held for up to 30 s until it passes. The ambulance also picks the least congested exit at each junction. Under heavy load, ambulances stop for under 1 s on average, against about 20 s for other vehicles.
   - Every change goes through `TrafficSignal.setPhase()`, which rejects illegal sequences (e.g. N-S green → E-W green) with an `InvalidSignalStateException`. **Two conflicting greens are therefore impossible.**

## Sample console session

```
  ID   Junction                  Phase       Left  NS-queue EW-queue Crossed
  J1   9th Main x 27th Cross     N-S Green    12s        0        3      41
  J5   11th Main x 30th Cross    All Red       1s        2        4      57
  ...
  Signal map  (N = North-South green, E = East-West green, n/e = amber, R = all red)
                   9th Main     11th Main     13th Main
  27th Cross  ----[N]-----  ----[E]-----  ----[n]-----
```
