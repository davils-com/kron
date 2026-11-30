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

import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

private fun isIdCharacter(character: Char): Boolean =
    character in 'a'..'z' || character in '0'..'9' || character == '.' || character == '-'

class JobIdTest : FunSpec({
    context("ids") {
        test("accept lower case names with digits, dots and dashes") {
            JobId("sync.inventory-1").toString() shouldBe "sync.inventory-1"
            JobId.parseOrNull("0") shouldBe JobId("0")
        }

        test("refuse names that are no keys") {
            shouldThrow<IllegalArgumentException> { JobId("Sync Inventory") }
            JobId.parseOrNull("") shouldBe null
            JobId.parseOrNull(".leading") shouldBe null
            JobId.parseOrNull("-leading") shouldBe null
            JobId.parseOrNull("a".repeat(SchedulerLimits.MAX_JOB_ID_LENGTH + 1)) shouldBe null
            JobId.isValid("a".repeat(SchedulerLimits.MAX_JOB_ID_LENGTH)) shouldBe true
        }

        test("refuse every hostile text and show it escaped") {
            val foreign = HostileFragments.all.filter { fragment -> !fragment.all(::isIdCharacter) }
            foreign.forEach { fragment ->
                val text = "job$fragment"
                JobId.isValid(text) shouldBe false
                val message = shouldThrow<IllegalArgumentException> { JobId(text) }.message.orEmpty()
                isSafeToShow(message) shouldBe true
                message shouldContain "A job id"
            }
        }

        test("accept only what keeps its grammar") {
            checkAll(Arb.string(maxSize = 200)) { text ->
                val id = JobId.parseOrNull(text)
                val isKept = id?.let { parsed -> parsed.value == text && text.all(::isIdCharacter) } != false
                isKept shouldBe true
            }
        }
    }
})
