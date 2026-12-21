# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 2.1.0 - 2026-12-21

### Added

- **`Scheduler.reconcile(ClockDisruption)`.** A scheduler can be told what it cannot see on its own: a sleep of the
  machine (`Resumed`), a wall clock that was set (`Jumped`), a new zone of the system (`ZoneChanged`) or a change it
  cannot name (`Unknown`). Every waiting job is checked against the wall clock as it is now: a time missed by more
  than the misfire threshold misfires once by its policy, cron jobs keep their wall times and never fire twice for a
  time they fired at, jobs on durations move with a `Jumped` and otherwise never wait longer than their delay or
  interval, and paused and running jobs keep their state. kron still watches nothing itself.
- **`ClockDisruption.ZoneChanged` and `Scheduler.zone`.** Cron jobs without a zone of their own and jobs scheduled
  later follow the new zone; cron jobs with their own zone keep it.
- **`JobEvent.Rescheduled`** with the previous and the next time and the cause, and **`JobEvent.Misfired.cause`**, the
  change of the clock that showed a miss, or `null` when the job noticed it when it came due. The scheduler log writes
  `Rescheduled` at info with the fields `previous`, `next` and `cause`, and a misfire with its `cause`.
- **The meters `kron.scheduler.reconciliations` and `kron.scheduler.rescheduled`.**
- **`VirtualClock.jump`** in `kron-testing` sets the virtual wall clock without moving its time source, as a sleep of
  the machine or a correction of the time does.

### Fixed

- **A job on an absolute time fired early after the wall clock went back.** A scheduler waits for a job on its
  monotonic time source; when the wall clock was set back while it waited, a cron job or a job at an instant fired
  before its time on the wall clock and took that time as done. Such a job now waits again until the wall clock reaches
  its time. Jobs on durations still fire after their delay or interval on the time source.

## 2.0.1 - 2026-12-21

### Fixed

- A cancelled persistent job could have its record written back by a run that was still saving it, so that it stayed in
  the store. Saving and forgetting a record of a job no longer overlap, and a forgotten job saves nothing.

## 2.0.0 - 2026-12-21

kron runs on Kotlin/Native: every module gains the targets `linuxX64`, `macosArm64` and `mingwX64` beside `jvm` and
`wasmJs`, and `kron-knot` and `kron-kheck` are folded into `kron-core`, which logs to `kore-kheck` instead of
`kheck-api`. Built with Kotlin 2.5.0, Kreate 5.12.0 and Gradle 9.9.4 on Kore 3.4.1, kollect 3.0.0, konfetti 2.1.1,
kontinuity 3.0.0, kaml 1.2.1, Knot 4.0.0 and kotlinx-datetime 0.9.0.

### Added

- **Kotlin/Native.** `kron-core`, `kron-kaml` and `kron-testing` are published for `linuxX64`, `macosArm64` and
  `mingwX64` with the same API and behaviour as on the JVM and on Wasm. A scheduler runs on
  real threads there; its counters are atomics of `kotlin.concurrent.atomics` and its state stays behind the guards of
  Kore. The tests of `commonUnitTest` run on the native target of the host, and the native tests of the other hosts
  are compiled on every machine.

### Removed

- **Breaking: `kron-knot` and `kron-kheck` are gone; `kron-core` holds them.** The knot shutdown tasks
  (`ShutdownPlanBuilder.scheduler`, `Shutdown.adopt`), the report of failed runs (`Scheduler.reportFailures`) and the
  scheduler log (`Scheduler.logTo`) live in the package `com.davils.kron.core` with unchanged behaviour, and
  `kron-core` brings `knot-shutdown`, `knot-failure` and `kore-kheck` as API dependencies. The bill of materials no
  longer names the two modules; their 1.0.0 artifacts stay on `https://repo.davils.com`.

### Changed

- **Breaking: the scheduler log writes to the logger of `kore-kheck`.** kheck 3.0.0 removed `kheck-api` in favour of
  `com.davils:kore-kheck` of Kore, so `Scheduler.logTo` takes a `com.davils.kore.kheck.Logger` and `kron-core` brings
  `kore-kheck` as an API dependency instead of `kheck-api`. The records, their levels, messages and fields are those
  of 1.0.0. Any logger of kheck 3.0.0 or later implements this API.
- **Breaking: kron builds on the current majors of the Davils libraries,** whose types appear in its API: Kore 3.4.1,
  kollect 3.0.0, konfetti 2.1.1, kontinuity 3.0.0 and Knot 4.0.0. An application that uses kron together with them
  moves to these versions as well.
- **Events go to a konfetti topic through `isolated` of Kore,** which replaced `contained` in Kore 3.0.0: a topic that
  throws a `CancellationException` of its own counts as a rejected event instead of cancelling the scheduler.
- **The zone of the system is read through `TimeZoneContext.System` of kotlinx-datetime 0.9.0,** and a local time of a
  cron expression in a gap or an overlap of its zone resolves through `TransitionHandler.USE_OFFSET_BEFORE`, the
  behaviour of 1.0.0 named explicitly.
- **kron is compiled with Kotlin 2.5.0** at language version 2.5 and API version 2.4, so it needs Kotlin 2.5 or newer
  to compile against. The Wasm tests run on Node.js 24.22.1, the default of Kotlin 2.5.0.
- **The pipeline runs kotlin-workflow 2.2.0** and checks `develop`, `main` and every tag on Linux, Windows and macOS;
  a macOS host builds and publishes the klibs of every target.

### Migration

| 1.0.0 | 2.0.0 |
|---|---|
| `com.davils:kron-knot`, `com.davils:kron-kheck` | `com.davils:kron-core`, which brings knot-shutdown, knot-failure and kore-kheck along |
| `import com.davils.kron.knot.scheduler`, `adopt`, `reportFailures` | `import com.davils.kron.core.scheduler`, `adopt`, `reportFailures` |
| `import com.davils.kron.kheck.logTo` | `import com.davils.kron.core.logTo` |
| `import com.davils.kheck.api.Logger` | `import com.davils.kore.kheck.Logger` |
| `TimeZone.of(id)` for `SchedulerBuilder.zone` | `TimeZoneContext.System.get(id)` of kotlinx-datetime 0.9.0 |

## 1.0.0 - 2026-11-30

The first version of kron: the scheduler of Davils as an open source library under the Apache License 2.0, for Kotlin
on the JVM and on `wasmJs`, built with Kreate 5.5.2 and Gradle 9.9.2 on Kore 2.5.0, kollect 1.1.0, konfetti 1.1.1,
kontinuity 1.2.0, kaml 1.0.1, Knot 1.3.0 and kheck 1.0.3 and published to `https://repo.davils.com`. The code comes from
the scheduler of an internal Davils project and builds on the Davils libraries that replace its common modules:
kontinuity for the stages around runs, kollect for meters, spans and health, konfetti for events, kaml for records in
YAML, knot for the shutdown and the failure handler and kheck for logging. kron starts no thread and touches no file: a
store of the application decides where records live.

### Added

- **`kron-core`**: one-time, delayed, interval and cron jobs; overlap (`Skip`, `Queue`, `Concurrent`) and misfire
  (`RunOnce`, `Skip`) policies, timeouts, jitter from an `Entropy` and kontinuity stages around every run; pause,
  resume, run now and cancel; persisted state behind the `JobStore` SPI; meters in a kollect registry, a span per run,
  health as a kollect `HealthIndicator` and events on `Scheduler.events` and the konfetti topic `kron.jobs`.
- **Cron expressions** with five or six fields, names, ranges, steps, `L`, `LW`, `nW`, `dL`, `d#n` and macros, read by
  a hand-written scanner and bounded by `SchedulerLimits`.
- **`kron-kaml`**: job records as YAML through kaml, with `YamlJobStore` over a `RecordStorage` of the application.
- **`kron-knot`**: the scheduler as tasks of a knot shutdown and failed runs reported to the failure handler of knot.
- **`kron-kheck`**: the events of a scheduler written as records of a kheck logger.
- **`kron-testing`**: `VirtualClock` and `MemoryJobStore`.
