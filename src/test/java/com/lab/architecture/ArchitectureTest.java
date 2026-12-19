package com.lab.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les règles de la section « Règles à respecter » des consignes : le build casse si l'une d'elles est enfreinte
 * (ARCH-006).
 */
@AnalyzeClasses(packages = "com.lab", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "com.lab.*.domain..";
    private static final String APPLICATION = "com.lab.*.application..";
    private static final String ADAPTER = "com.lab.*.adapter..";

    // Règle 1 : adapter -> application -> domain, jamais l'inverse.
    @ArchTest
    static final ArchRule dependenciesShouldPointTowardsTheDomain = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Domain")
            .definedBy(DOMAIN)
            .layer("Application")
            .definedBy(APPLICATION)
            .layer("Adapter")
            .definedBy(ADAPTER)
            .whereLayer("Adapter")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Application")
            .mayOnlyBeAccessedByLayers("Adapter")
            .whereLayer("Domain")
            .mayOnlyBeAccessedByLayers("Application", "Adapter");

    // Règle 2 : domaine pur, aucun framework ni I/O (ARCH-001).
    @ArchTest
    static final ArchRule domainShouldDependOnNoFramework = noClasses()
            .that()
            .resideInAPackage(DOMAIN)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "org.springframework..",
                    "jakarta.persistence..",
                    "jakarta.transaction..",
                    "jakarta.validation..",
                    "org.hibernate..",
                    "com.fasterxml.jackson..",
                    "tools.jackson..",
                    "com.rabbitmq..",
                    "org.slf4j..")
            .because("le domaine ne dépend que de la bibliothèque standard (ARCH-001)");

    // Règle 3 : contextes étanches ; shared ne contient que de la technique.
    @ArchTest
    static final ArchRule installationShouldNotKnowParc = noClasses()
            .that()
            .resideInAPackage("com.lab.installation..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("com.lab.parc..");

    @ArchTest
    static final ArchRule parcShouldNotKnowInstallation = noClasses()
            .that()
            .resideInAPackage("com.lab.parc..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("com.lab.installation..");

    @ArchTest
    static final ArchRule sharedShouldNotKnowAnyContext = noClasses()
            .that()
            .resideInAPackage("com.lab.shared..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.lab.installation..", "com.lab.parc..");

    // Les adaptateurs entrants passent par les cas d'usage, jamais par les ports ou les adaptateurs sortants.
    @ArchTest
    static final ArchRule inboundAdaptersShouldNotReachPortsOrOutboundAdapters = noClasses()
            .that()
            .resideInAPackage("com.lab.*.adapter.in..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.lab.*.domain.port..", "com.lab.*.adapter.out..");

    @ArchTest
    static final ArchRule outboundAdaptersShouldNotReachInboundAdaptersOrUseCases = noClasses()
            .that()
            .resideInAPackage("com.lab.*.adapter.out..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.lab.*.adapter.in..", APPLICATION);

    // Règle 5 : les événements sont des records (ou la sealed interface qui les regroupe).
    @ArchTest
    static final ArchRule eventsShouldBeRecordsOrSealedInterfaces = classes()
            .that()
            .resideInAPackage("com.lab.*.domain.event..")
            .and()
            .doNotHaveSimpleName("package-info")
            .should(beARecordOrASealedInterface());

    // Un cas d'usage est une classe concrète <Action>UseCase de la couche application, sans interface (DEVIATIONS.md).
    @ArchTest
    static final ArchRule springServicesShouldBeUseCasesInApplication = classes()
            .that()
            .areAnnotatedWith(Service.class)
            .should()
            .haveSimpleNameEndingWith("UseCase")
            .andShould()
            .resideInAPackage(APPLICATION);

    @ArchTest
    static final ArchRule useCasesShouldBeConcreteSpringServicesInApplication = classes()
            .that()
            .haveSimpleNameEndingWith("UseCase")
            .should()
            .beAnnotatedWith(Service.class)
            .andShould()
            .notBeInterfaces()
            .andShould()
            .resideInAPackage(APPLICATION);

    // ADR-0002 : l'agrégat et son événement sont enregistrés dans la même transaction, ouverte par le cas d'usage.
    @ArchTest
    static final ArchRule useCasesShouldOpenTheTransaction = methods()
            .that()
            .arePublic()
            .and()
            .areDeclaredInClassesThat()
            .haveSimpleNameEndingWith("UseCase")
            .should()
            .beAnnotatedWith(Transactional.class);

    // JAVA-009 : l'heure vient d'un Clock injecté.
    @ArchTest
    static final ArchRule timeShouldComeFromAnInjectedClock = noClasses()
            .should()
            .callMethod(Instant.class, "now")
            .orShould()
            .callMethod(LocalDate.class, "now")
            .orShould()
            .callMethod(LocalDateTime.class, "now")
            .orShould()
            .callMethod(LocalTime.class, "now")
            .orShould()
            .callMethod(OffsetDateTime.class, "now")
            .orShould()
            .callMethod(ZonedDateTime.class, "now")
            .because("now() sans Clock rend le code non testable (JAVA-009)");

    // JAVA-008 : injection par constructeur.
    @ArchTest
    static final ArchRule noFieldInjection = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    private static ArchCondition<JavaClass> beARecordOrASealedInterface() {
        return new ArchCondition<>("be a record or a sealed interface") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                Class<?> type = javaClass.reflect();
                boolean isAllowed = type.isRecord() || (type.isInterface() && type.isSealed());
                events.add(new SimpleConditionEvent(
                        javaClass, isAllowed, javaClass.getName() + " n'est ni un record ni une sealed interface"));
            }
        };
    }
}
