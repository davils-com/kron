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

import java.time.Duration

plugins {
    id("kron.base")
}

kreate {
    assurance {
        standards {
            enabled = true
            reviewEvery = Duration.ofDays(365)

            inventory {
                includes.set(setOf("*.md", "kron-*/src/**"))
            }

            document("POSIX crontab") {
                note = "The five fields of a cron expression, their ranges, lists, ranges, steps and the rule that a restricted day of month and day of week match either."
                url = "https://pubs.opengroup.org/onlinepubs/9799919799/utilities/crontab.html"
            }
            document("Quartz cron expressions") {
                note = "The seconds field and the special characters L, W, LW and # of the day fields."
                url = "https://www.quartz-scheduler.org/documentation/quartz-2.3.0/tutorials/crontrigger.html"
            }
            iso("8601") {
                note = "Date and time: the weekdays from Monday to Sunday and the instants of the records."
            }
            github("eggert/tz") {
                note = "The time zone database behind kotlinx-datetime that cron expressions resolve their local times in."
                tags = """^\d{4}[a-z]$"""
            }
            unicode {
                note = "Control, format and bidirectional characters of job ids and cron texts are escaped wherever they are shown."
            }
        }
    }
}
