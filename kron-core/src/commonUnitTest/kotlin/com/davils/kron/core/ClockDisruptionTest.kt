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

import com.davils.kheck.testing.RecordingLogger
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.record.LogValue
import com.davils.kron.core.fixture.JOB_ID
import com.davils.kron.core.fixture.START
import com.davils.kron.core.internal.SchedulerLog
import com.davils.kron.core.job.Misfire
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlin.time.Duration.Companion.minutes

private const val CAUSE: String = "cause"

private val plusOne: TimeZone = UtcOffset(hours = 1).asTimeZone()

class ClockDisruptionTest : FunSpec({
    context("values") {
        test("compare by what they hold") {
            ClockDisruption.Resumed(1.minutes) shouldBe ClockDisruption.Resumed(1.minutes)
            ClockDisruption.Resumed(1.minutes) shouldNotBe ClockDisruption.Resumed()
            ClockDisruption.Resumed().hashCode() shouldBe ClockDisruption.Resumed().hashCode()
            ClockDisruption.Jumped(1.minutes) shouldBe ClockDisruption.Jumped(1.minutes)
            ClockDisruption.Jumped(1.minutes) shouldNotBe ClockDisruption.Jumped((-1).minutes)
            ClockDisruption.Jumped(1.minutes).hashCode() shouldBe 1.minutes.hashCode()
            ClockDisruption.ZoneChanged(plusOne) shouldBe ClockDisruption.ZoneChanged(plusOne)
            ClockDisruption.ZoneChanged(plusOne) shouldNotBe ClockDisruption.ZoneChanged(TimeZone.UTC)
            ClockDisruption.ZoneChanged(plusOne).hashCode() shouldBe plusOne.hashCode()
            ClockDisruption.Resumed().equals(ClockDisruption.Unknown) shouldBe false
            ClockDisruption.Jumped(1.minutes).equals(ClockDisruption.Unknown) shouldBe false
            ClockDisruption.ZoneChanged(plusOne).equals(ClockDisruption.Unknown) shouldBe false
        }

        test("show what they hold") {
            ClockDisruption.Resumed(1.minutes).toString() shouldBe "Resumed(asleepFor=1m)"
            ClockDisruption.Jumped((-1).minutes).toString() shouldBe "Jumped(delta=-1m)"
            ClockDisruption.ZoneChanged(TimeZone.UTC).toString() shouldBe "ZoneChanged(UTC)"
            ClockDisruption.Unknown.toString() shouldBe "Unknown"
        }

        test("refuse a negative sleep") {
            shouldThrow<IllegalArgumentException> { ClockDisruption.Resumed((-1).minutes) }
        }

        test("name their cause in events") {
            val misfire = JobEvent.Misfired(
                id = JOB_ID,
                scheduledAt = START,
                policy = Misfire.Skip,
                cause = ClockDisruption.Unknown,
            )
            val moved = JobEvent.Rescheduled(
                id = JOB_ID,
                previous = START,
                next = null,
                cause = ClockDisruption.Unknown,
            )
            val unexplained = JobEvent.Misfired(id = JOB_ID, scheduledAt = START, policy = Misfire.Skip, cause = null)

            misfire.toString() shouldContain "cause=Unknown"
            moved.toString() shouldContain "next=none"
            val timed = JobEvent.Rescheduled(id = JOB_ID, previous = START, next = START, cause = moved.cause)
            timed.toString() shouldContain "next=$START"
            unexplained.toString() shouldContain "cause=none"
            ClockDisruption.Resumed().toString() shouldBe "Resumed(asleepFor=unknown)"
        }
    }

    context("records") {
        test("tell a moved time with its cause") {
            val logger = RecordingLogger()
            val log = SchedulerLog(logger)

            log.write(
                JobEvent.Rescheduled(
                    id = JOB_ID,
                    previous = START,
                    next = START + 1.minutes,
                    cause = ClockDisruption.Resumed(),
                ),
            )
            val zoned = ClockDisruption.ZoneChanged(plusOne)
            log.write(JobEvent.Rescheduled(id = JOB_ID, previous = START, next = null, cause = zoned))

            logger.messages shouldBe List(2) { "moved the time of a job after a change of the clock" }
            logger.levels shouldBe listOf(LogLevel.Info, LogLevel.Info)
            logger.events.first().fields[CAUSE] shouldBe LogValue.Text("resumed")
            logger.events.last().fields[CAUSE] shouldBe LogValue.Text("zone_changed")
            logger.events.last().fields["next"] shouldBe LogValue.Text("none")
        }

        test("tell the cause of a miss only when there is one") {
            val logger = RecordingLogger()
            val log = SchedulerLog(logger)

            val jumped = ClockDisruption.Jumped(1.minutes)
            log.write(JobEvent.Misfired(id = JOB_ID, scheduledAt = START, policy = Misfire.RunOnce, cause = jumped))
            log.write(JobEvent.Misfired(id = JOB_ID, scheduledAt = START, policy = Misfire.RunOnce, cause = null))

            logger.events.first().fields[CAUSE] shouldBe LogValue.Text("jumped")
            logger.events.last().fields[CAUSE] shouldBe null
        }
    }
})
