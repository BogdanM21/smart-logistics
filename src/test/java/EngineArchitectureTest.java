import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.*;
import org.junit.jupiter.api.Test;

class EngineArchitectureTest {
  @Test
  void engineDependsOnlyOnJavaAndItsOwnModels() {
    classes()
        .that()
        .resideInAPackage("..planning.engine..")
        .should()
        .onlyDependOnClassesThat()
        .resideInAnyPackage("java..", "com.smartlogistics.planning.engine..")
        .check(
            new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.smartlogistics"));
  }
}
