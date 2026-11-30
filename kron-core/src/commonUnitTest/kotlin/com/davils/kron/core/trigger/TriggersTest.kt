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

package com.davils.kron.core.trigger

import com.davils.kore.core.validation.validate
import com.davils.kron.core.fixture.START
import com.davils.kron.core.fixture.expression
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.TimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val SUBJECT: String = "trigger"
private const val DAILY: String = "0 3 * * *"

class TriggersTest : FunSpec({
    context("fingerprints") {
        test("name every kind of trigger with what decides its fire times") {
            once(START).fingerprint shouldBe "once:$START"
            once(1.minutes).fingerprint shouldBe "delayed:1m"
            every(1.minutes, mode = EveryMode.FixedDelay).fingerprint shouldBe "every:1m:FixedDelay"
            cron(expression(DAILY), TimeZone.UTC).fingerprint shouldBe "cron:$DAILY@UTC"
            cron(expression(DAILY)).fingerprint shouldBe "cron:$DAILY@"
        }
    }

    context("validation") {
        test("refuses an interval that is not positive and negative or infinite delays") {
            every(0.seconds, initialDelay = (-1).seconds).validate(SUBJECT).errors.size shouldBe 2
            every(Duration.INFINITE).validate(SUBJECT).isValid shouldBe false
            once((-1).seconds).validate(SUBJECT).isValid shouldBe false
            once(START).validate(SUBJECT).isValid shouldBe true
            cron(expression(DAILY)).validate(SUBJECT).isValid shouldBe true
        }
    }

    context("identity") {
        test("compares triggers by what they hold") {
            val triggers = listOf(
                once(START),
                once(1.minutes),
                every(1.minutes),
                cron(expression(DAILY), TimeZone.UTC),
            )
            val copies = listOf(
                once(START),
                once(1.minutes),
                every(1.minutes),
                cron(expression(DAILY), TimeZone.UTC),
            )

            triggers shouldBe copies
            triggers.map(Trigger::hashCode) shouldBe copies.map(Trigger::hashCode)
            triggers.forEach { trigger -> trigger.equals(START) shouldBe false }
            every(1.minutes) shouldNotBe every(1.minutes, initialDelay = 1.seconds)
            every(1.minutes) shouldNotBe every(1.minutes, mode = EveryMode.FixedDelay)
            every(1.minutes) shouldNotBe every(2.minutes)
            cron(expression(DAILY)) shouldNotBe cron(expression(DAILY), TimeZone.UTC)
            cron(expression(DAILY)) shouldNotBe cron(expression("0 4 * * *"))
            cron(expression(DAILY)).toString() shouldBe "Cron(CronExpression(\"$DAILY\"), zone=)"
            triggers.map(Trigger::toString) shouldBe listOf(
                "Once($START)",
                "Delayed(1m)",
                "Every(1m, initialDelay=0s, FixedRate)",
                "Cron(CronExpression(\"$DAILY\"), zone=UTC)",
            )
        }
    }
})
