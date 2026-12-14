package com.smartkash.asistente;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameStartingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Reglas de arquitectura del servicio, comprobadas sobre las clases compiladas. */
@AnalyzeClasses(packages = "com.smartkash.asistente")
class ArquitecturaTest {

    private static final String PAQUETE_SEGURIDAD = "com.smartkash.asistente.seguridad..";
    private static final String PAQUETE_RESUMENES = "com.smartkash.asistente.resumenes..";
    private static final String PAQUETE_CLASIFICACION = "com.smartkash.asistente.clasificacion..";

    /** Frameworks que las reglas de negocio no deben conocer. */
    private static final String[] FRAMEWORKS = {
            "org.springframework..", "jakarta.persistence..",
            "com.fasterxml.jackson..", "tools.jackson.."};

    /** El dominio es Java puro. */
    @ArchTest
    static final ArchRule dominio_no_depende_de_frameworks =
            noClasses().that().resideInAPackage("..dominio..")
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    /** Los casos de uso tampoco dependen de frameworks: Spring los crea desde los adaptadores. */
    @ArchTest
    static final ArchRule aplicacion_no_depende_de_frameworks =
            noClasses().that().resideInAPackage("..aplicacion..")
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    /** Las reglas de negocio se escriben como código, no como anotaciones que otro debe ejecutar. */
    @ArchTest
    static final ArchRule el_negocio_no_usa_las_anotaciones_de_validacion =
            noClasses().that().resideInAnyPackage("..dominio..", "..aplicacion..")
                    .should().dependOnClassesThat().resideInAPackage("jakarta.validation..");

    /** Las dependencias van de fuera hacia dentro: el negocio no conoce a quien lo usa. */
    @ArchTest
    static final ArchRule el_negocio_no_conoce_los_adaptadores =
            noClasses().that().resideInAnyPackage("..dominio..", "..aplicacion..")
                    .should().dependOnClassesThat().resideInAnyPackage("..adaptadores..", PAQUETE_SEGURIDAD);

    /** La web no lee datos por su cuenta: los pide al caso de uso. */
    @ArchTest
    static final ArchRule la_web_no_usa_la_persistencia =
            noClasses().that().resideInAPackage("..adaptadores.web..")
                    .should().dependOnClassesThat().resideInAPackage("..adaptadores.persistencia..");

    /** Un controlador tampoco usa los repositorios, aunque sean interfaces del negocio. */
    @ArchTest
    static final ArchRule la_web_no_usa_los_repositorios =
            noClasses().that().resideInAPackage("..adaptadores.web..")
                    .should().dependOnClassesThat(resideInAPackage("..puertos..")
                            .and(simpleNameStartingWith("Repositorio")));

    /** Las rutas HTTP solo se publican desde los adaptadores web. */
    @ArchTest
    static final ArchRule las_rutas_solo_se_publican_en_los_adaptadores_web =
            classes().that().areAnnotatedWith(RestController.class).and().areTopLevelClasses()
                    .should().resideInAPackage("..adaptadores.web..");

    /** Las funcionalidades reciben el token ya validado y no dependen de las clases de seguridad. */
    @ArchTest
    static final ArchRule las_funcionalidades_no_dependen_de_la_seguridad =
            noClasses().that().resideInAnyPackage(PAQUETE_RESUMENES, PAQUETE_CLASIFICACION)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_SEGURIDAD);

    /** Las áreas de negocio no dependen entre sí: comparten únicamente el paquete común de IA. */
    @ArchTest
    static final ArchRule resumenes_no_depende_de_clasificacion =
            noClasses().that().resideInAPackage(PAQUETE_RESUMENES)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_CLASIFICACION);

    /** Las áreas de negocio no dependen entre sí: comparten únicamente el paquete común de IA. */
    @ArchTest
    static final ArchRule clasificacion_no_depende_de_resumenes =
            noClasses().that().resideInAPackage(PAQUETE_CLASIFICACION)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_RESUMENES);

    /** Las anotaciones de validación solo se usan en la entrada web, donde Spring las ejecuta. */
    @ArchTest
    static final ArchRule la_validacion_solo_se_usa_en_la_web =
            noClasses().that().resideOutsideOfPackage("..adaptadores.web..")
                    .should().dependOnClassesThat().resideInAPackage("jakarta.validation..");

    /** La seguridad es común a todo el servicio: no depende de ninguna funcionalidad. */
    @ArchTest
    static final ArchRule la_seguridad_no_depende_de_las_funcionalidades =
            noClasses().that().resideInAPackage(PAQUETE_SEGURIDAD)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..dominio..", "..aplicacion..", "..puertos..", "..adaptadores..");
}
