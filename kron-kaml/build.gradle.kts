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

plugins {
    id("kron.kotlin-library")
}

kreate {
    project {
        description = "The persistence SPI of kron in YAML: the records of jobs written and read with kaml through a " +
            "storage the application provides, without any access to files, for the JVM, WebAssembly and Kotlin/Native."
    }
}

dependencies {
    commonMainApi(project(":kron-core"))
    commonMainApi(libs.kaml.core)
}

val testConfigurations: Set<String> = setOf(
    "commonUnitTestImplementation",
    "wasmJsTestImplementation",
    "nativeTestImplementation",
)

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(project(":kron-testing")))
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
}
