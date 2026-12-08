package com.mobile.skwirl.buildlogic

import org.gradle.api.Project

/**
 * Workaround for the incremental KSP failure "Number of loaded files in snapshots differs"
 * (https://github.com/google/ksp/issues/3334). Remove it once a KSP release fixes that issue (ADR-0002).
 *
 * With AGP's built-in Kotlin, a KSP task's own `classes` output is also on its input classpath. Gradle creates that
 * directory before the task runs, and since KSP 2.3.15 a run with nothing to process leaves it there, empty. The next
 * run then snapshots one classpath entry more for an unchanged path list, and fails until `clean`.
 */
internal fun Project.deleteEmptyKspClassOutput() {
    tasks.configureEach {
        // Matched by name because build-logic does not compile against the KSP Gradle plugin.
        if (javaClass.name.startsWith(KSP_TASK_CLASS)) {
            doLast("deleteEmptyKspClassOutput") {
                // File.delete() removes a directory only when it is empty, so generated classes are kept.
                outputs.files.filter { it.name == "classes" && it.isDirectory }.forEach { it.delete() }
            }
        }
    }
}

private const val KSP_TASK_CLASS = "com.google.devtools.ksp.gradle.KspAATask"
