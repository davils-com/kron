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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.jvm.JvmInline

/**
 * The id of a job, unique within a [Scheduler] and the key under which a [JobStore] keeps its [JobRecord].
 *
 * An id starts with a lower case letter or a digit, continues with lower case letters, digits, dots and dashes and is
 * at most [SchedulerLimits.MAX_JOB_ID_LENGTH] characters long, such as `billing.invoices-nightly`. So it can be used as
 * a key, a label of a meter and a name in a store without escaping.
 *
 * @property value the id.
 * @throws IllegalArgumentException if [value] is not a valid id; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class JobId(public val value: String) {
    init {
        require(isValid(value)) { invalidMessage(value) }
    }

    /**
     * Returns the id.
     *
     * @return the id, which needs no escaping.
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The check of ids.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String =
            "A job id starts with a lower case letter or a digit and holds only those, dots and dashes, at most " +
                "${SchedulerLimits.MAX_JOB_ID_LENGTH} of them: "

        /**
         * Returns whether [text] is a valid id.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [JobId].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean {
            val isSized = text.isNotEmpty() && text.length <= SchedulerLimits.MAX_JOB_ID_LENGTH
            return isSized && isLeading(text.first()) && text.all(::isFollowing)
        }

        /**
         * Returns the id of [text], or `null` if it is not valid.
         *
         * @param text the text of the id.
         * @return the id, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): JobId? {
            if (!isValid(text)) return null
            return JobId(text)
        }

        private fun isLeading(character: Char): Boolean = character in 'a'..'z' || character in '0'..'9'

        private fun isFollowing(character: Char): Boolean = isLeading(character) || character == '.' || character == '-'

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
