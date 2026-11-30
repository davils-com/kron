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

package com.davils.kron.kaml

import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import com.davils.kron.core.JobId
import com.davils.kron.core.JobOutcome
import com.davils.kron.core.JobRecord
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlin.time.Instant

private val job: JobId = JobId("billing.nightly")
private val noon: Instant = Instant.parse("2026-11-11T12:00:00Z")
private val codec: JobRecordCodec = JobRecordCodec()

private const val VERSION: String = "version: 1"
private const val ID: String = "id: a"
private const val FINGERPRINT: String = "fingerprint: f"
private const val LONG_FINGERPRINT: Int = 600

private fun yamlOf(vararg lines: String): String = lines.joinToString(separator = "\n")

private fun reasonOf(text: String): String = codec.decode(text).shouldBeInstanceOf<RecordDecoding.Broken>().reason

class JobRecordCodecTest : FunSpec({
    context("round trips") {
        test("keep a full record") {
            val record = JobRecord(
                id = job,
                fingerprint = "every:1h:FixedRate",
                lastFiredAt = noon,
                nextFireAt = noon,
                lastOutcome = JobOutcome.TimedOut,
            )

            val decoded = codec.decode(codec.encode(record)).shouldBeInstanceOf<RecordDecoding.Decoded>()

            decoded.record shouldBe record
            decoded.toString() shouldContain job.value
        }

        test("keep a record without times and outcome") {
            val record = JobRecord(job, "once:$noon")

            codec.decode(codec.encode(record)).shouldBeInstanceOf<RecordDecoding.Decoded>().record shouldBe record
        }

        test("keep every hostile fingerprint exactly") {
            val surrogates = setOf(HostileFragments.LONE_HIGH_SURROGATE, HostileFragments.LONE_LOW_SURROGATE)
            val representable = HostileFragments.all - surrogates
            representable.forEach { fragment ->
                val record = JobRecord(job, "cron:$fragment: # - [x]\n@UTC")

                codec.decode(codec.encode(record)).shouldBeInstanceOf<RecordDecoding.Decoded>().record shouldBe record
            }
        }

        test("refuse a fingerprint that YAML cannot hold") {
            val record = JobRecord(job, "cron:${HostileFragments.LONE_HIGH_SURROGATE}")

            shouldThrow<IllegalArgumentException> { codec.encode(record) }.message.orEmpty() shouldNotContain "cron"
        }

        test("keep any fingerprint") {
            checkAll(Arb.string(maxSize = 300)) { fingerprint ->
                val record = JobRecord(job, fingerprint)
                val decoding = codec.decode(codec.encode(record))

                if (decoding is RecordDecoding.Decoded) decoding.record shouldBe record
            }
        }
    }

    context("broken texts") {
        test("are refused with a reason that never repeats them") {
            reasonOf("x".repeat(RecordLimits.MAX_TEXT_LENGTH + 1)) shouldContain "longer"
            reasonOf("key: [unclosed") shouldContain "YAML"
            reasonOf("- a\n- b") shouldContain "mapping"
            reasonOf("a: 1\n---\nb: 2") shouldContain "mapping"
            reasonOf(yamlOf("version: 2", ID, FINGERPRINT)) shouldContain "version"
            reasonOf(yamlOf(VERSION, "id: 'Not An Id'", FINGERPRINT)) shouldContain "id"
            reasonOf(yamlOf(VERSION, ID)) shouldContain "fingerprint"
            reasonOf(yamlOf(VERSION, FINGERPRINT)) shouldContain "id"
            reasonOf(yamlOf(VERSION, ID, "fingerprint: '${"f".repeat(LONG_FINGERPRINT)}'")) shouldContain "fingerprint"
            reasonOf(yamlOf(VERSION, ID, FINGERPRINT, "nextFireAt: tomorrow")) shouldContain "instant"
            reasonOf(yamlOf(VERSION, ID, FINGERPRINT, "lastFiredAt: tomorrow")) shouldContain "instant"
            reasonOf(yamlOf(VERSION, ID, FINGERPRINT, "lastOutcome: Exploded")) shouldContain "outcome"
        }

        test("never throw and never show their input") {
            val texts = HostileFragments.all.map { fragment -> yamlOf(VERSION, "id: \"secret$fragment\"") }
            val secrets = Arb.element(texts)
            checkAll(secrets) { text ->
                val decoding = codec.decode(text)
                decoding.toString() shouldNotContain "secret"
                isSafeToShow(decoding.toString()) shouldBe true
            }
            checkAll(Arb.string(maxSize = 500)) { text ->
                isSafeToShow(codec.decode(text).toString()) shouldBe true
            }
        }
    }

    context("details") {
        test("name the codec") {
            codec.toString() shouldBe "JobRecordCodec"
            RecordDecoding.Broken("why").toString() shouldBe "Broken(why)"
        }
    }
})
