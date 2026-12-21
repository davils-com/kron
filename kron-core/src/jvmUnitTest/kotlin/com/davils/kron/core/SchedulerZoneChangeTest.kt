/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kron.core

import com.davils.kron.core.cron.CronExpression
import com.davils.kron.core.cron.CronParsing
import com.davils.kron.core.trigger.cron
import com.davils.kron.testing.VirtualClock
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private const val HALF_PAST_TWO: String = "30 2 * * *"

private val berlin: TimeZone = TimeZoneContext.System.get("Europe/Berlin")
private val saturday: Instant = Instant.parse("2026-03-28T12:00:00Z")
private val job: JobId = JobId("billing.nightly")

@OptIn(ExperimentalCoroutinesApi::class)
class SchedulerZoneChangeTest : FunSpec({
    test("a new zone with daylight saving time moves a cron job into its skipped hour once") {
        runTest {
            val scheduler = scheduler(backgroundScope) {
                clock = VirtualClock(testScheduler.timeSource, saturday)
                timeSource = testScheduler.timeSource
                zone = TimeZone.UTC
            }
            val expression = CronExpression.parse(HALF_PAST_TWO).shouldBeInstanceOf<CronParsing.Parsed>().expression
            val scheduled = scheduler.schedule(job, cron(expression)) { }
            val handle = scheduled.shouldBeInstanceOf<ScheduleResult.Scheduled>().job
            runCurrent()

            scheduler.reconcile(ClockDisruption.ZoneChanged(berlin))
            runCurrent()
            handle.state.value shouldBe JobState.Waiting(Instant.parse("2026-03-29T01:30:00Z"))
            advanceTimeBy(14.hours)
            runCurrent()

            handle.state.value shouldBe JobState.Waiting(Instant.parse("2026-03-30T00:30:00Z"))
        }
    }
})
