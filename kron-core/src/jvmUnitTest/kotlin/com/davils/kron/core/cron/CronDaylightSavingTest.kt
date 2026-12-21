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

package com.davils.kron.core.cron

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Instant

private const val HALF_PAST_TWO: String = "30 2 * * *"
private const val SPRING_FIRE: String = "2026-03-29T01:30:00Z"
private const val AUTUMN_FIRE: String = "2026-10-25T00:30:00Z"

private val berlin: TimeZone = TimeZoneContext.System.get("Europe/Berlin")

private fun next(text: String, after: String): Instant? {
    val expression = CronExpression.parse(text).shouldBeInstanceOf<CronParsing.Parsed>().expression
    return expression.next(Instant.parse(after), berlin)
}

class CronDaylightSavingTest : FunSpec({
    context("daylight saving time") {
        test("fires once after a skipped hour") {
            next(text = HALF_PAST_TWO, after = "2026-03-28T12:00:00Z") shouldBe Instant.parse(SPRING_FIRE)
            next(text = HALF_PAST_TWO, after = SPRING_FIRE) shouldBe Instant.parse("2026-03-30T00:30:00Z")
        }

        test("fires once in a repeated hour") {
            next(text = HALF_PAST_TWO, after = "2026-10-24T12:00:00Z") shouldBe Instant.parse(AUTUMN_FIRE)
            next(text = HALF_PAST_TWO, after = AUTUMN_FIRE) shouldBe Instant.parse("2026-10-26T01:30:00Z")
            next(text = "* * * * * *", after = "2026-10-25T01:30:00Z") shouldBe Instant.parse("2026-10-25T02:00:00Z")
        }
    }
})
