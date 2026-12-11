package com.tfassbender.bucketlist

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import org.junit.jupiter.api.Test

/** The architecture rules from doc/tech_stack.md ("ArchUnit rules"). Checks the production classes only. */
class ArchitectureTest {

    private val productionClasses: JavaClasses = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("com.tfassbender.bucketlist")

    @Test
    fun `top-level packages have no dependency cycles`() {
        slices().matching("com.tfassbender.bucketlist.(*)..")
            .should().beFreeOfCycles()
            .check(productionClasses)
    }

    @Test
    fun `model packages are plain Kotlin`() {
        noClasses().that().resideInAPackage("..model..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "io.quarkus..", "jakarta..", "com.fasterxml.jackson..", "io.vertx..", "java.nio.file..",
            )
            .because("domain rules must stay free of frameworks and file I/O")
            .check(productionClasses)
    }

    @Test
    fun `features and storage don't depend on rest`() {
        noClasses().that().resideInAnyPackage("..auth..", "..space..", "..image..", "..storage..")
            .should().dependOnClassesThat().resideInAPackage("..rest..")
            .check(productionClasses)
    }

    @Test
    fun `only rest uses JAX-RS`() {
        noClasses().that().resideOutsideOfPackage("..rest..")
            .should().dependOnClassesThat().resideInAPackage("jakarta.ws.rs..")
            .check(productionClasses)
    }

    @Test
    fun `storage doesn't depend on features`() {
        noClasses().that().resideInAPackage("..storage..")
            .should().dependOnClassesThat().resideInAnyPackage("..auth..", "..space..", "..image..")
            .check(productionClasses)
    }
}
