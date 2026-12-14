package br.edu.ifpa.saudecerta.arquitetura;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

class TabelasPorModuloTest {

    @Test
    void entidadesDaAgendaUsamPrefixoAge() {
        var classesDeProducao = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.edu.ifpa.saudecerta.agenda");

        classes().that().areAnnotatedWith(Entity.class)
                .should(new ArchCondition<JavaClass>("declarar @Table com o prefixo age_") {
                    @Override
                    public void check(JavaClass entidade, ConditionEvents eventos) {
                        String tabela = entidade.tryGetAnnotationOfType(Table.class)
                                .map(Table::name)
                                .orElse("");
                        eventos.add(new SimpleConditionEvent(entidade, tabela.startsWith("age_"),
                                entidade.getName() + ": @Table(name = \"" + tabela
                                        + "\") deveria começar com age_"));
                    }
                })
                .check(classesDeProducao);
    }
}
