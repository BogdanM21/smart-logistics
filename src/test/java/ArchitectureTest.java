
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ArchitectureTest {

    private static final JavaClasses CLASSES =
            new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages("com.smartlogistics");

    @Test
    void controllersShouldNotDependOnRepositories() {
        noClasses()
                .that().resideInAPackage("..controller..")
                .should().dependOnClassesThat()
                .resideInAPackage("..repository..")
                .check(CLASSES);
    }

    @Test
    void controllersAndDtosShouldNotDependOnJpaEntities() {
        noClasses()
                .that().resideInAnyPackage("..controller..", "..dto..")
                .should().dependOnClassesThat()
                .areAnnotatedWith(Entity.class)
                .check(CLASSES);
    }

    @Test
    void servicesShouldNotDependOnControllers() {
        noClasses()
                .that().resideInAPackage("..service..")
                .should().dependOnClassesThat()
                .resideInAPackage("..controller..")
                .check(CLASSES);
    }

    @Test
    void repositoriesShouldNotDependOnUpperLayers() {
        noClasses()
                .that().resideInAPackage("..repository..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(
                        "..controller..",
                        "..service..",
                        "..dto.."
                )
                .check(CLASSES);
    }

    @Test
    void entitiesShouldNotDependOnUpperLayers() {
        noClasses()
                .that().resideInAPackage("..entity..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(
                        "..controller..",
                        "..service..",
                        "..repository..",
                        "..dto.."
                )
                .check(CLASSES);
    }

    @Test
    void dtosShouldNotDependOnApplicationLayers() {
        noClasses()
                .that().resideInAPackage("..dto..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(
                        "..controller..",
                        "..service..",
                        "..repository.."
                )
                .check(CLASSES);
    }

    @Test
    void modulesShouldBeFreeOfCycles() {
        slices()
                .matching("com.smartlogistics.(*)..")
                .should().beFreeOfCycles()
                .check(CLASSES);
    }
}