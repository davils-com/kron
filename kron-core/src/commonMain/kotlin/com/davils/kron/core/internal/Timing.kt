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

package com.davils.kron.core.internal

import com.davils.kron.core.ClockDisruption
import com.davils.kron.core.JobRecord
import com.davils.kron.core.trigger.EveryMode
import com.davils.kron.core.trigger.Trigger
import kotlinx.datetime.TimeZone
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration
import kotlin.time.Instant

@OptIn(ExperimentalAtomicApi::class)
internal class Timing(private val trigger: Trigger, zone: TimeZone) {
    private val currentZone = AtomicReference(zone)

    val isAwaitingRuns: Boolean get() = (trigger as? Trigger.Every)?.mode == EveryMode.FixedDelay

    val isOnWallClock: Boolean get() = trigger is Trigger.Once || trigger is Trigger.Cron

    val zone: TimeZone get() = currentZone.load()

    fun initial(record: JobRecord?, now: Instant): Instant? {
        val known = record?.takeIf { stored -> stored.fingerprint == trigger.fingerprint } ?: return first(now)
        return known.nextFireAt ?: first(now).takeIf { known.lastFiredAt == null }
    }

    fun following(scheduled: Instant, finished: Instant): Instant? = when (trigger) {
        is Trigger.Once -> null
        is Trigger.Delayed -> null
        is Trigger.Every -> every(trigger, scheduled, finished)
        is Trigger.Cron -> trigger.expression.next(scheduled, zone)
    }

    fun resumed(now: Instant): Instant? = when (trigger) {
        is Trigger.Once -> null
        is Trigger.Delayed -> null
        is Trigger.Every -> now + trigger.interval
        is Trigger.Cron -> trigger.expression.next(now, zone)
    }

    fun realigned(due: Instant, now: Instant, anchor: Instant?, disruption: ClockDisruption): Instant? {
        if (disruption is ClockDisruption.ZoneChanged) {
            return rezoned(due = due, now = now, anchor = anchor, changed = disruption.zone)
        }
        return moved(due = due, now = now, anchor = anchor, disruption = disruption)
    }

    private fun moved(due: Instant, now: Instant, anchor: Instant?, disruption: ClockDisruption): Instant? {
        if (disruption is ClockDisruption.Jumped && !isOnWallClock) return due + disruption.delta
        return ahead(due = due, now = now, anchor = anchor)
    }

    private fun rezoned(due: Instant, now: Instant, anchor: Instant?, changed: TimeZone): Instant? {
        val isFollowing = trigger is Trigger.Cron && trigger.zone == null
        if (!isFollowing) return due
        currentZone.store(changed)
        return ahead(due = due, now = now, anchor = anchor)
    }

    private fun ahead(due: Instant, now: Instant, anchor: Instant?): Instant? {
        if (due <= now) return due
        return when (trigger) {
            is Trigger.Once -> due
            is Trigger.Delayed -> minOf(a = due, b = now + trigger.after)
            is Trigger.Every -> minOf(a = due, b = now + spanOf(trigger, anchor))
            is Trigger.Cron -> trigger.expression.next(latest(now, anchor), zone)
        }
    }

    private fun first(now: Instant): Instant? = when (trigger) {
        is Trigger.Once -> trigger.at
        is Trigger.Delayed -> now + trigger.after
        is Trigger.Every -> now + trigger.initialDelay
        is Trigger.Cron -> trigger.expression.next(now, zone)
    }

    private fun every(every: Trigger.Every, scheduled: Instant, finished: Instant): Instant = when (every.mode) {
        EveryMode.FixedRate -> scheduled + every.interval
        EveryMode.FixedDelay -> finished + every.interval
    }

    private fun spanOf(every: Trigger.Every, anchor: Instant?): Duration {
        if (anchor == null) return every.initialDelay
        return every.interval
    }

    private fun latest(now: Instant, anchor: Instant?): Instant {
        if (anchor == null) return now
        return maxOf(a = now, b = anchor)
    }
}
