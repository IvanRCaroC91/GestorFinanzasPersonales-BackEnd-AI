package com.smartkash.asistente;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Reglas de arquitectura del servicio, comprobadas sobre las clases compiladas. */
@AnalyzeClasses(packages = "com.smartkash.asistente")
class ArquitecturaTest {

    /** Las anotaciones de validación solo se usan en la entrada web, donde Spring las ejecuta. */
    @ArchTest
    static final ArchRule la_validacion_solo_se_usa_en_la_web =
            noClasses().that().resideOutsideOfPackage("..adaptadores.web..")
                    .should().dependOnClassesThat().resideInAPackage("jakarta.validation..");

    /** La seguridad es común a todo el servicio: no depende de ninguna funcionalidad. */
    @ArchTest
    static final ArchRule la_seguridad_no_depende_de_las_funcionalidades =
            noClasses().that().resideInAPackage("com.smartkash.asistente.seguridad..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..dominio..", "..aplicacion..", "..puertos..", "..adaptadores..");
}
