package br.edu.ifpa.saudecerta.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ArquiteturaTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importaClassesDeProducao() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.edu.ifpa.saudecerta");
    }

    @Test
    void dominioNaoDependeDePersistenciaNemDeFrameworkWeb() {
        noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..", "org.springframework.data..", "org.springframework.web..")
                .check(classes);
    }

    @Test
    void apiNaoAcessaDominioNemInfraestrutura() {
        noClasses().that().resideInAPackage("..api..")
                .should().dependOnClassesThat().resideInAnyPackage("..domain..", "..infra..")
                .check(classes);
    }

    @Test
    void aplicacaoNaoAcessaInfraestrutura() {
        noClasses().that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("..infra..")
                .check(classes);
    }
}
