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
    id("org.jetbrains.kotlin.multiplatform")
    id("kron.base")
    id("kron.dependency-locking")
    id("kron.git-hooks")
    id("kron.trivy")
    id("kron.assurance")
    id("kron.platform")
    id("kron.web-tools")
    id("kron.testing")
    id("kron.detekt")
    id("kron.coverage")
    id("kron.api-validation")
    id("kron.docs")
    id("kron.publish")
    id("kron.archives")
    id("kron.tool-classpaths")
}

kreate {
    assurance {
        advisories {
            configurations = setOf(
                "jvmCompileClasspath",
                "jvmRuntimeClasspath",
                "jvmUnitTestCompileClasspath",
                "jvmUnitTestRuntimeClasspath",
                "wasmJsCompileClasspath",
                "wasmJsRuntimeClasspath",
                "wasmJsTestCompileClasspath",
                "wasmJsTestRuntimeClasspath",
                "linuxX64CompileKlibraries",
                "linuxX64TestCompileKlibraries",
                "macosArm64CompileKlibraries",
                "macosArm64TestCompileKlibraries",
                "mingwX64CompileKlibraries",
                "mingwX64TestCompileKlibraries",
            )
        }
    }
}
