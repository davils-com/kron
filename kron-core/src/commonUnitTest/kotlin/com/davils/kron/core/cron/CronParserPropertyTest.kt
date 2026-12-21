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

import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

private val grammar: List<String> = listOf(
    "*", "?", "/", "-", ",", "L", "W", "#", "0", "1", "5", "7", "12", "31", "59", "99", "MON", "jan", "@daily", " ",
    "\t", "x",
)
private val pieces: List<String> = grammar + HostileFragments.all
private const val ASKED: Int = 20

private val noon: Instant = Instant.parse("2026-11-11T12:00:00Z")

private fun firesStrictlyAfter(expression: CronExpression) {
    var instant = noon
    repeat(ASKED) {
        val next = expression.next(instant, TimeZone.UTC) ?: error("an expression with a time")
        (next > instant) shouldBe true
        instant = next
    }
}

class CronParserPropertyTest : FunSpec({
    context("adversarial texts") {
        test("never throw and show every reason safely") {
            checkAll(Arb.string(maxSize = 300)) { text ->
                val parsing = CronExpression.parse(text)
                if (parsing is CronParsing.Invalid) isSafeToShow(parsing.reason) shouldBe true
                isSafeToShow(parsing.toString()) shouldBe true
            }
        }

        test("built from the grammar either parse to an expression in the future or are refused") {
            val texts = Arb.list(Arb.element(pieces), 1..24).map { parts -> parts.joinToString("") }
            checkAll(texts) { text ->
                val parsing = CronExpression.parse(text)
                val reason = (parsing as? CronParsing.Invalid)?.reason.orEmpty()
                val expression = (parsing as? CronParsing.Parsed)?.expression
                val next = expression?.next(noon, TimeZone.UTC)
                isSafeToShow(reason) shouldBe true
                (next == null || next > noon) shouldBe true
            }
        }
    }

    context("valid expressions") {
        test("fire strictly after the instant they are asked about") {
            val expression = CronExpression.parse("*/7 * * * * *").shouldBeInstanceOf<CronParsing.Parsed>().expression
            firesStrictlyAfter(expression)
        }
    }
})
