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

import com.davils.kaml.core.Yaml
import com.davils.kaml.core.YamlParseResult
import com.davils.kaml.core.node.YamlNode
import com.davils.kaml.core.node.get
import com.davils.kaml.core.node.int
import com.davils.kaml.core.node.string
import com.davils.kaml.core.node.yamlMapping
import com.davils.kron.core.JobId
import com.davils.kron.core.JobOutcome
import com.davils.kron.core.JobRecord
import com.davils.kron.core.SchedulerLimits
import kotlin.time.Instant

private const val VERSION: String = "version"
private const val ID: String = "id"
private const val FINGERPRINT: String = "fingerprint"
private const val LAST_FIRED_AT: String = "lastFiredAt"
private const val NEXT_FIRE_AT: String = "nextFireAt"
private const val LAST_OUTCOME: String = "lastOutcome"
private const val CURRENT_VERSION: Int = 1

/**
 * Writes a [JobRecord] as a YAML document and reads it back, with kaml.
 *
 * A record is a mapping of `version`, `id`, `fingerprint` and, when set, `lastFiredAt`, `nextFireAt` and
 * `lastOutcome`; instants are written in ISO 8601. Reading is strict: a text longer than
 * [RecordLimits.MAX_TEXT_LENGTH], a text that is no single YAML mapping, an unknown version or a field that is
 * missing or malformed is [RecordDecoding.Broken], and the reason never repeats the input. Immutable and thread safe.
 *
 * @property yaml the kaml instance that parses and emits, with its limits; [Yaml.Default] by default.
 * @since 1.0.0
 */
public class JobRecordCodec(public val yaml: Yaml = Yaml.Default) {
    /**
     * Returns the YAML text of [record].
     *
     * The fingerprints of the triggers of kron are plain text; a record built by hand whose fingerprint holds a lone
     * surrogate, `U+FFFE` or `U+FFFF`, which no YAML document can hold, is refused.
     *
     * @param record the record.
     * @return the text.
     * @throws IllegalArgumentException if the fingerprint holds a character that YAML cannot represent; the message
     * does not repeat it.
     * @since 1.0.0
     */
    public fun encode(record: JobRecord): String {
        val node = yamlMapping {
            VERSION to CURRENT_VERSION
            ID to record.id.value
            FINGERPRINT to record.fingerprint
            record.lastFiredAt?.let { instant -> LAST_FIRED_AT to instant.toString() }
            record.nextFireAt?.let { instant -> NEXT_FIRE_AT to instant.toString() }
            record.lastOutcome?.let { outcome -> LAST_OUTCOME to outcome.name }
        }
        return yaml.emit(node)
    }

    /**
     * Reads the record in [text].
     *
     * Never throws for any text.
     *
     * @param text the YAML text, possibly hostile.
     * @return the record, or why the text holds none.
     * @since 1.0.0
     */
    public fun decode(text: String): RecordDecoding {
        val root = rootOf(text) ?: return broken(rootlessReason(text))
        val unknown = broken(UNKNOWN_VERSION).takeIf { root[VERSION].int() != CURRENT_VERSION }
        return unknown ?: identified(root)
    }

    /**
     * Returns the codec.
     *
     * @return the codec.
     * @since 1.0.0
     */
    override fun toString(): String = "JobRecordCodec"

    private fun rootOf(text: String): YamlNode.Mapping? {
        val bounded = text.takeIf { found -> found.length <= RecordLimits.MAX_TEXT_LENGTH }
        val parsed = bounded?.let(yaml::parse) as? YamlParseResult.Parsed ?: return null
        return parsed.stream.single?.root as? YamlNode.Mapping
    }

    private fun rootlessReason(text: String): String =
        TOO_LONG.takeIf { text.length > RecordLimits.MAX_TEXT_LENGTH } ?: NO_MAPPING

    private fun identified(root: YamlNode.Mapping): RecordDecoding {
        val id = root[ID].string()?.let(JobId::parseOrNull) ?: return broken(NO_ID)
        return fingerprinted(root, id)
    }

    private fun fingerprinted(root: YamlNode.Mapping, id: JobId): RecordDecoding {
        val text = root[FINGERPRINT].string()
        val fingerprint = text?.takeIf { found -> found.length <= SchedulerLimits.MAX_FINGERPRINT_LENGTH }
            ?: return broken(NO_FINGERPRINT)
        return decoded(root = root, id = id, fingerprint = fingerprint)
    }

    private fun decoded(root: YamlNode.Mapping, id: JobId, fingerprint: String): RecordDecoding {
        val lastFiredText = root[LAST_FIRED_AT].string()
        val nextFireText = root[NEXT_FIRE_AT].string()
        val outcomeText = root[LAST_OUTCOME].string()
        val lastFiredAt = lastFiredText?.let(Instant::parseOrNull)
        val nextFireAt = nextFireText?.let(Instant::parseOrNull)
        val lastOutcome = JobOutcome.entries.firstOrNull { entry -> entry.name == outcomeText }
        val isBadInstant = isBroken(lastFiredText, lastFiredAt) || isBroken(nextFireText, nextFireAt)
        val reason = BAD_INSTANT.takeIf { isBadInstant } ?: BAD_OUTCOME.takeIf { isBroken(outcomeText, lastOutcome) }
        if (reason != null) return broken(reason)
        val record = JobRecord(
            id = id,
            fingerprint = fingerprint,
            lastFiredAt = lastFiredAt,
            nextFireAt = nextFireAt,
            lastOutcome = lastOutcome,
        )
        return RecordDecoding.Decoded(record)
    }

    private fun isBroken(text: String?, value: Any?): Boolean = text != null && value == null

    private companion object {
        const val TOO_LONG: String = "the text is longer than ${RecordLimits.MAX_TEXT_LENGTH} characters"
        const val NO_MAPPING: String = "the text is no valid YAML with a single mapping"
        const val UNKNOWN_VERSION: String = "the version is missing or unknown"
        const val NO_ID: String = "the id is missing or no valid job id"
        const val NO_FINGERPRINT: String = "the fingerprint is missing or too long"
        const val BAD_INSTANT: String = "an instant is no ISO 8601 instant"
        const val BAD_OUTCOME: String = "the outcome is unknown"

        fun broken(reason: String): RecordDecoding = RecordDecoding.Broken(reason)
    }
}
