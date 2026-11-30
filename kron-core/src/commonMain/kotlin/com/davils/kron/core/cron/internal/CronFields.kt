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

import com.davils.kron.core.SchedulerLimits

private const val SEPARATOR: Char = ','
private const val WILDCARD: String = "*"
private const val ANY: String = "?"

internal object CronFields {
    fun parse(field: CronField, text: String): CronFieldParsing {
        val parts = text.split(SEPARATOR)
        if (parts.size > SchedulerLimits.MAX_CRON_ITEMS) return tooMany(field)
        val items = parts.map { part -> CronItems.of(field, part) }
        val failure = items.firstNotNullOfOrNull { item -> item as? CronItem.Failed }
        return failure?.let { found -> CronFieldParsing.Failed(found.reason) } ?: parsed(text, items)
    }

    private fun tooMany(field: CronField): CronFieldParsing =
        CronFieldParsing.Failed("the ${field.label} holds more than ${SchedulerLimits.MAX_CRON_ITEMS} items")

    private fun parsed(text: String, items: List<CronItem>): CronFieldParsing {
        val values = items.filterIsInstance<CronItem.Values>().flatMap { item -> item.values }
        val rules = items.filterIsInstance<CronItem.Rule>().map { item -> item.rule }
        val isWildcard = text == WILDCARD || text == ANY
        return CronFieldParsing.Parsed(CronFieldValues(values.toSet(), rules.toSet(), isWildcard))
    }
}
