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

package com.davils.kron.core.cron.internal

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val MAX_DIGITS: Int = 4
private const val RADIX: Int = 10

internal object CronText {
    fun isDigit(character: Char): Boolean = character in '0'..'9'

    fun isWord(text: String): Boolean = text.isNotEmpty() && text.all { character -> isWordCharacter(character) }

    fun numberOrNull(text: String): Int? {
        val isNumber = text.isNotEmpty() && text.length <= MAX_DIGITS && text.all(::isDigit)
        if (!isNumber) return null
        return text.fold(0) { total, digit -> total * RADIX + (digit - '0') }
    }

    fun upperAscii(text: String): String = buildString(text.length) {
        text.forEach { character -> append(upperOf(character)) }
    }

    fun fieldsOf(text: String): List<String> = buildList {
        val current = StringBuilder()
        text.forEach { character ->
            if (character == ' ' || character == '\t') {
                flush(current)
                return@forEach
            }
            current.append(character)
        }
        flush(current)
    }

    @OptIn(DavilsInternal::class)
    fun quoted(text: String): String = SafeText.quoted(text)

    private fun MutableList<String>.flush(current: StringBuilder) {
        if (current.isEmpty()) return
        add(current.toString())
        current.clear()
    }

    private fun isWordCharacter(character: Char): Boolean =
        isDigit(character) || character in 'a'..'z' || character in 'A'..'Z'

    private fun upperOf(character: Char): Char {
        if (character in 'a'..'z') return character - ('a' - 'A')
        return character
    }
}
