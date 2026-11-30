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

import com.davils.kore.testing.isSafeToShow
import com.davils.kron.core.SchedulerLimits
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

private const val DAILY_AT_THREE: String = "0 3 * * *"
private const val TEN_O_CLOCK: String = "2026-11-11T10:00:00Z"
private const val TEN_PAST_SEVEN: String = "2026-11-11T10:07:00Z"
private const val NOVEMBER_ELEVENTH: String = "2026-11-11T00:00:00Z"
private const val NOVEMBER_FOURTEENTH: String = "2026-11-14T00:00:00Z"
private const val HALF_PAST_TEN: String = "2026-11-11T10:30:00Z"
private const val MAY_FIRST: String = "2026-05-01T00:00:00Z"
private const val MAY_TWENTY_NINTH: String = "2026-05-29T00:00:00Z"
private const val NEAREST_TO_THIRTY_FIRST: String = "0 0 31W * *"
private const val NOVEMBER_FIRST: String = "2026-11-01T00:00:00Z"
private const val MINUTE: String = "minute"
private const val DAY_OF_MONTH: String = "day of month"
private const val AUGUST_FIRST: String = "2026-08-01T00:00:00Z"
private const val NOVEMBER_TWELFTH: String = "2026-11-12T00:00:00Z"
private const val DAY_OF_WEEK: String = "day of week"

private fun expression(text: String): CronExpression =
    CronExpression.parse(text).shouldBeInstanceOf<CronParsing.Parsed>().expression

private fun reason(text: String): String = CronExpression.parse(text).shouldBeInstanceOf<CronParsing.Invalid>().reason

private fun next(text: String, after: String): Instant? = expression(text).next(Instant.parse(after), TimeZone.UTC)

private fun at(text: String): Instant = Instant.parse(text)

class CronExpressionTest : FunSpec({
    context("fields") {
        test("reads five fields with the second at zero") {
            next(text = DAILY_AT_THREE, after = "2026-11-11T12:00:00Z") shouldBe at("2026-11-12T03:00:00Z")
        }

        test("reads six fields with the second first") {
            next(text = "30 */10 * * * *", after = TEN_O_CLOCK) shouldBe at("2026-11-11T10:00:30Z")
        }

        test("reads steps, ranges, lists and open ranges") {
            next(text = "*/15 * * * *", after = TEN_PAST_SEVEN) shouldBe at("2026-11-11T10:15:00Z")
            next(text = "1-10/3 * * * *", after = "2026-11-11T10:05:00Z") shouldBe at(TEN_PAST_SEVEN)
            next(text = "5/20 * * * *", after = "2026-11-11T10:06:00Z") shouldBe at("2026-11-11T10:25:00Z")
            next(text = "0 9,17 * * *", after = TEN_O_CLOCK) shouldBe at("2026-11-11T17:00:00Z")
        }

        test("reads names of months and days and Sunday as seven") {
            next(text = "0 0 * JAN-MAR,DEC SUN,7", after = NOVEMBER_ELEVENTH) shouldBe at("2026-12-06T00:00:00Z")
            next(text = "0 12 * * mon-fri", after = NOVEMBER_FOURTEENTH) shouldBe at("2026-11-16T12:00:00Z")
        }

        test("reads macros in any case") {
            next(text = "@hourly", after = HALF_PAST_TEN) shouldBe at("2026-11-11T11:00:00Z")
            next(text = "@YEARLY", after = HALF_PAST_TEN) shouldBe at("2027-01-01T00:00:00Z")
            next(text = "@weekly", after = HALF_PAST_TEN) shouldBe at("2026-11-15T00:00:00Z")
            next(text = "@annually", after = HALF_PAST_TEN) shouldBe at("2027-01-01T00:00:00Z")
            next(text = "@monthly", after = HALF_PAST_TEN) shouldBe at("2026-12-01T00:00:00Z")
            next(text = "@daily", after = HALF_PAST_TEN) shouldBe at(NOVEMBER_TWELFTH)
            next(text = "@midnight", after = HALF_PAST_TEN) shouldBe at(NOVEMBER_TWELFTH)
        }

        test("separates fields by spaces and tabs") {
            next(text = "0\t3  *\t* *", after = "2026-11-11T12:00:00Z") shouldBe at("2026-11-12T03:00:00Z")
        }
    }

    context("days") {
        test("fire when either the day of the month or the day of the week matches") {
            next(text = "0 0 13 * 5", after = NOVEMBER_FOURTEENTH) shouldBe at("2026-11-20T00:00:00Z")
            next(text = "0 0 ? * MON", after = NOVEMBER_ELEVENTH) shouldBe at("2026-11-16T00:00:00Z")
            next(text = "0 0 12 * 5", after = NOVEMBER_ELEVENTH) shouldBe at(NOVEMBER_TWELFTH)
        }

        test("find the last day and the last weekday of a month") {
            next(text = "0 0 L * *", after = "2028-02-01T00:00:00Z") shouldBe at("2028-02-29T00:00:00Z")
            next(text = "0 0 LW * *", after = MAY_FIRST) shouldBe at(MAY_TWENTY_NINTH)
        }

        test("find the weekday nearest to a day within its month") {
            next(text = "0 0 15W * *", after = AUGUST_FIRST) shouldBe at("2026-08-14T00:00:00Z")
            next(text = "0 0 1W * *", after = "2026-07-31T00:00:00Z") shouldBe at("2026-08-03T00:00:00Z")
            next(text = NEAREST_TO_THIRTY_FIRST, after = MAY_FIRST) shouldBe at(MAY_TWENTY_NINTH)
            next(text = NEAREST_TO_THIRTY_FIRST, after = NOVEMBER_FIRST) shouldBe at("2026-11-30T00:00:00Z")
            next(text = "0 0 16W * *", after = AUGUST_FIRST) shouldBe at("2026-08-17T00:00:00Z")
            next(text = "0 0 12W * *", after = AUGUST_FIRST) shouldBe at("2026-08-12T00:00:00Z")
        }

        test("find the last and the nth weekday of a month") {
            next(text = "0 0 * * 5L", after = NOVEMBER_FIRST) shouldBe at("2026-11-27T00:00:00Z")
            next(text = "0 0 * * MON#2", after = NOVEMBER_FIRST) shouldBe at("2026-11-09T00:00:00Z")
        }

        test("find no time for a day that never comes") {
            next(text = "0 0 30 2 *", after = NOVEMBER_ELEVENTH) shouldBe null
        }
    }

    context("refusals") {
        test("name what is wrong with an expression") {
            reason("* * *") shouldContain "five or six fields"
            reason("61 * * * *") shouldContain MINUTE
            reason("* * * * MON#6") shouldContain "between 1 and 5"
            reason("0 0 40W * *") shouldContain DAY_OF_MONTH
            reason("*/0 * * * *") shouldContain "step"
            reason("5-1 * * * *") shouldContain MINUTE
            reason("0 0 * * FOOL") shouldContain DAY_OF_WEEK
            reason("0 0 * * FOO#1") shouldContain DAY_OF_WEEK
            reason("x * * * *") shouldContain MINUTE
            reason("1/x * * * *") shouldContain "step"
            reason("1-99 * * * *") shouldContain MINUTE
            reason("0 0 0 * *") shouldContain DAY_OF_MONTH
            reason("0 0 * * MON#0") shouldContain "between 1 and 5"
            reason("*/x * * * *") shouldContain "step"
            reason("0 0 123W * *") shouldContain DAY_OF_MONTH
            reason("0 0 AW * *") shouldContain DAY_OF_MONTH
            reason("0 0 * * L") shouldContain DAY_OF_WEEK
            reason("0 0 * * ~") shouldContain DAY_OF_WEEK
            reason("12345 * * * *") shouldContain MINUTE
        }

        test("refuse signs, which are no numbers of a field") {
            reason("+5 * * * *") shouldContain MINUTE
            reason("-5 * * * *") shouldContain MINUTE
        }

        test("refuse a text longer than the limit before it reads it") {
            val text = "0 ".repeat(SchedulerLimits.MAX_CRON_LENGTH)

            reason(text) shouldContain "at most"
        }

        test("refuse a field with more items than the limit") {
            val items = List(SchedulerLimits.MAX_CRON_ITEMS + 1) { "1" }.joinToString(",")

            reason("$items * * * *") shouldContain "more than"
        }

        test("show a hostile text escaped") {
            val invalid = CronExpression.parse("\u001b[2J * * * *").shouldBeInstanceOf<CronParsing.Invalid>()

            isSafeToShow(invalid.reason) shouldBe true
            isSafeToShow(invalid.toString()) shouldBe true
            invalid.text shouldBe "\u001b[2J * * * *"
        }
    }

    context("identity") {
        test("is equal to an expression of the same text") {
            val first = expression(DAILY_AT_THREE)

            first shouldBe expression(DAILY_AT_THREE)
            first shouldNotBe expression("0 4 * * *")
            first.hashCode() shouldBe expression(DAILY_AT_THREE).hashCode()
            first.toString() shouldBe "CronExpression(\"0 3 * * *\")"
            first.equals(DAILY_AT_THREE) shouldBe false
        }

        test("compares the results of parsing") {
            val parsed = CronExpression.parse(DAILY_AT_THREE)
            val invalid = CronExpression.parse("x")

            parsed shouldBe CronExpression.parse(DAILY_AT_THREE)
            parsed.hashCode() shouldBe CronExpression.parse(DAILY_AT_THREE).hashCode()
            parsed.toString() shouldContain "0 3 * * *"
            invalid shouldBe CronExpression.parse("x")
            invalid.hashCode() shouldBe CronExpression.parse("x").hashCode()
            invalid shouldNotBe parsed
            invalid shouldNotBe CronExpression.parse("y")
            invalid shouldNotBe CronExpression.parse("x * * * * * *")
            parsed shouldNotBe invalid
        }
    }
})
