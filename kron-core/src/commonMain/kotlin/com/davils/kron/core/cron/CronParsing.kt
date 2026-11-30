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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * The result of [CronExpression.parse].
 *
 * @since 1.0.0
 */
public sealed interface CronParsing {
    /**
     * The text is an expression.
     *
     * @property expression the expression.
     * @since 1.0.0
     */
    public class Parsed internal constructor(public val expression: CronExpression) : CronParsing {
        /**
         * Tells whether [other] parsed the same expression.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Parsed && expression == other.expression

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = expression.hashCode()

        /**
         * Returns the result.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "Parsed($expression)"
    }

    /**
     * The text is no expression.
     *
     * @property text the text as it was given, possibly hostile; show it escaped.
     * @property reason why it is none, with every part of the text escaped.
     * @since 1.0.0
     */
    public class Invalid internal constructor(public val text: String, public val reason: String) : CronParsing {
        /**
         * Tells whether [other] refused the same text for the same reason.
         *
         * @param other the object to compare with.
         * @return `true` if [other] is equal.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Invalid && text == other.text && reason == other.reason

        /**
         * Returns a hash code consistent with [equals].
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = text.hashCode() * HASH_FACTOR + reason.hashCode()

        /**
         * Returns the result with the text escaped.
         *
         * @return the result.
         * @since 1.0.0
         */
        @OptIn(DavilsInternal::class)
        override fun toString(): String = "Invalid(${SafeText.quoted(text)}, $reason)"

        private companion object {
            const val HASH_FACTOR: Int = 31
        }
    }
}
