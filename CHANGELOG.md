# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
