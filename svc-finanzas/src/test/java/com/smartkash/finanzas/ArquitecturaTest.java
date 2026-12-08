package com.smartkash.finanzas;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameStartingWith;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Reglas de arquitectura del servicio de finanzas.
 *
 * <p>Qué hace: ArchUnit lee las clases compiladas del servicio (también las de prueba) y
 * comprueba que cada paquete solo depende de lo que le corresponde. Si alguien rompe una regla,
 * esta prueba falla. Así la arquitectura se protege sola y no depende de la memoria de quien
 * programa.</p>
 *
 * <p>Ojo: ArchUnit mira el código compilado, no el texto. Un {@code import} que no se usa
 * desaparece al compilar, así que no rompe ninguna regla; lo que cuenta es usar la clase.</p>
 */
@AnalyzeClasses(packages = "com.smartkash.finanzas")
class ArquitecturaTest {

    /** Paquetes de frameworks que las reglas de negocio no deben conocer. */
    private static final String[] FRAMEWORKS = {
            "org.springframework..", "jakarta.persistence..",
            "com.fasterxml.jackson..", "tools.jackson.."};

    private static final String PAQUETE_PERSISTENCIA_CUENTAS =
            "com.smartkash.finanzas.cuentas.adaptadores.persistencia";

    /** Paquete de las anotaciones de validación ({@code @NotNull}, {@code @Valid}...). */
    private static final String VALIDACION = "jakarta.validation..";

    private static final String PAQUETE_SEGURIDAD = "com.smartkash.finanzas.seguridad..";
    private static final String PAQUETE_CUENTAS = "com.smartkash.finanzas.cuentas..";
    private static final String PAQUETE_CATEGORIAS = "com.smartkash.finanzas.categorias..";
    private static final String PAQUETE_PRESUPUESTOS = "com.smartkash.finanzas.presupuestos..";
    private static final String PAQUETE_MOVIMIENTOS = "com.smartkash.finanzas.movimientos..";
    private static final String PAQUETE_INFORMES = "com.smartkash.finanzas.informes..";
    private static final String PAQUETE_METAS = "com.smartkash.finanzas.metas..";
    private static final String PAQUETE_SUGERENCIAS = "com.smartkash.finanzas.sugerencias..";
    private static final String PAQUETE_ASISTENTE = "com.smartkash.finanzas.asistente..";

    /** Todas las funcionalidades del servicio. */
    private static final String[] FUNCIONALIDADES = {
            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS, PAQUETE_INFORMES,
            PAQUETE_METAS, PAQUETE_SUGERENCIAS, PAQUETE_ASISTENTE};

    private static final String PAQUETE_PERSISTENCIA_CATEGORIAS =
            "com.smartkash.finanzas.categorias.adaptadores.persistencia";
    private static final String PAQUETE_PERSISTENCIA_PRESUPUESTOS =
            "com.smartkash.finanzas.presupuestos.adaptadores.persistencia";
    private static final String PAQUETE_PERSISTENCIA_MOVIMIENTOS =
            "com.smartkash.finanzas.movimientos.adaptadores.persistencia";

    /**
     * El dominio (las reglas de negocio) debe ser Java puro: nada de Spring, de JPA ni de la
     * librería de JSON, en ninguna de sus dos versiones de paquete.
     *
     * <p>Por qué: si las reglas dependen de un framework, ya no se pueden probar de forma rápida
     * y aislada, y cambiar de tecnología obligaría a reescribirlas.</p>
     */
    @ArchTest
    static final ArchRule dominio_no_depende_de_frameworks =
            noClasses().that().resideInAPackage("..dominio..")
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    /**
     * Los casos de uso tampoco dependen de frameworks. Spring los crea desde fuera, con clases de
     * configuración en los adaptadores, sin que ellos lo sepan; por eso se prueban con un
     * repositorio falso y sin arrancar nada.
     */
    @ArchTest
    static final ArchRule aplicacion_no_depende_de_frameworks =
            noClasses().that().resideInAPackage("..aplicacion..")
                    .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    /**
     * El dominio y los casos de uso tampoco usan las anotaciones de validación: sus reglas se
     * escriben como código Java (por ejemplo, el largo del nombre lo comprueba el constructor
     * de la cuenta).
     *
     * <p>Por qué: una anotación solo actúa si alguien la ejecuta, y eso lo hace Spring en la
     * entrada web. En el dominio daría una falsa sensación de protección: una cuenta creada
     * desde otra parte del código no pasaría por ella.</p>
     */
    @ArchTest
    static final ArchRule el_negocio_no_usa_las_anotaciones_de_validacion =
            noClasses().that().resideInAnyPackage("..dominio..", "..aplicacion..")
                    .should().dependOnClassesThat().resideInAPackage(VALIDACION);

    /**
     * Las anotaciones de validación solo aparecen en los adaptadores web, que es donde Spring
     * las ejecuta sobre lo que llega en la petición. En cualquier otro sitio no las ejecutaría
     * nadie.
     */
    @ArchTest
    static final ArchRule la_validacion_solo_se_usa_en_la_web =
            noClasses().that().resideOutsideOfPackage("..adaptadores.web..")
                    .should().dependOnClassesThat().resideInAPackage(VALIDACION);

    /**
     * La entidad JPA y la interfaz de Spring Data son detalles de cómo se guardan las cuentas.
     * Fuera del paquete de persistencia nadie debe usarlas: el resto del servicio pide las
     * cuentas por el puerto y recibe cuentas del negocio.
     *
     * <p>Por qué, si ya son privadas al paquete: hoy el compilador lo impide, pero bastaría con
     * añadir {@code public} para abrir la puerta. Esta regla la mantiene cerrada aunque eso
     * ocurra.</p>
     */
    @ArchTest
    static final ArchRule solo_la_persistencia_usa_la_entidad_y_spring_data =
            noClasses().that().resideOutsideOfPackage(PAQUETE_PERSISTENCIA_CUENTAS)
                    .should().dependOnClassesThat(
                            // name() compara el nombre completo de la clase, con su paquete.
                            name(PAQUETE_PERSISTENCIA_CUENTAS + ".CuentaEntidad")
                                    .or(name(PAQUETE_PERSISTENCIA_CUENTAS + ".CuentasSpringData")));

    /**
     * Las reglas de negocio no conocen a quien las usa: el dominio y los casos de uso no
     * dependen de los adaptadores (web, persistencia) ni de la configuración de seguridad.
     *
     * <p>Por qué: las dependencias van de fuera hacia dentro. Así se puede cambiar la forma de
     * exponer o guardar los datos sin tocar el negocio.</p>
     */
    @ArchTest
    static final ArchRule el_negocio_no_conoce_los_adaptadores =
            noClasses().that().resideInAnyPackage("..dominio..", "..aplicacion..")
                    .should().dependOnClassesThat().resideInAnyPackage("..adaptadores..", PAQUETE_SEGURIDAD);

    /**
     * La capa web no lee la base de datos por su cuenta: pide los datos al caso de uso. Así las
     * reglas (por ejemplo, que cada persona solo vea lo suyo) no se pueden saltar desde un
     * controlador.
     */
    @ArchTest
    static final ArchRule la_web_no_usa_la_persistencia =
            noClasses().that().resideInAPackage("..adaptadores.web..")
                    .should().dependOnClassesThat().resideInAPackage("..adaptadores.persistencia..");

    /**
     * Un controlador no usa los repositorios aunque sean interfaces del negocio: siempre pasa
     * por un caso de uso, que es donde se comprueban las reglas.
     */
    @ArchTest
    static final ArchRule la_web_no_usa_los_repositorios =
            noClasses().that().resideInAPackage("..adaptadores.web..")
                    .should().dependOnClassesThat(resideInAPackage("..puertos..")
                            .and(simpleNameStartingWith("Repositorio")));

    /**
     * Las rutas HTTP solo se publican desde los adaptadores web. Una ruta en otro sitio quedaría
     * fuera de la vista de quien revisa qué expone el servicio.
     *
     * <p>Solo cuenta las clases de primer nivel: una ruta anidada dentro de una clase de
     * prueba, que solo existe en el arranque de esa prueba, no forma parte del servicio.</p>
     */
    @ArchTest
    static final ArchRule las_rutas_solo_se_publican_en_los_adaptadores_web =
            classes().that().areAnnotatedWith(RestController.class).and().areTopLevelClasses()
                    .should().resideInAPackage("..adaptadores.web..");

    /**
     * La seguridad es común a todo el servicio y no depende de ninguna funcionalidad. Así sirve
     * igual para las cuentas que para las que vengan después.
     */
    @ArchTest
    static final ArchRule la_seguridad_no_depende_de_las_funcionalidades =
            noClasses().that().resideInAPackage(PAQUETE_SEGURIDAD)
                    .should().dependOnClassesThat().resideInAnyPackage(FUNCIONALIDADES);

    /**
     * Las funcionalidades tampoco dependen de las clases de seguridad del servicio: reciben el
     * token ya validado a través de Spring Security. Así se puede cambiar cómo se valida sin
     * tocar los controladores.
     */
    @ArchTest
    static final ArchRule las_funcionalidades_no_dependen_de_la_seguridad =
            noClasses().that().resideInAnyPackage(FUNCIONALIDADES)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_SEGURIDAD);

    /** La entidad y la interfaz Spring Data de categorías solo se usan en su paquete de persistencia. */
    @ArchTest
    static final ArchRule solo_la_persistencia_de_categorias_usa_su_entidad_y_spring_data =
            noClasses().that().resideOutsideOfPackage(PAQUETE_PERSISTENCIA_CATEGORIAS)
                    .should().dependOnClassesThat(
                            name(PAQUETE_PERSISTENCIA_CATEGORIAS + ".CategoriaEntidad")
                                    .or(name(PAQUETE_PERSISTENCIA_CATEGORIAS + ".CategoriasSpringData")));

    /** La entidad y la interfaz Spring Data de presupuestos solo se usan en su paquete de persistencia. */
    @ArchTest
    static final ArchRule solo_la_persistencia_de_presupuestos_usa_su_entidad_y_spring_data =
            noClasses().that().resideOutsideOfPackage(PAQUETE_PERSISTENCIA_PRESUPUESTOS)
                    .should().dependOnClassesThat(
                            name(PAQUETE_PERSISTENCIA_PRESUPUESTOS + ".PresupuestoEntidad")
                                    .or(name(PAQUETE_PERSISTENCIA_PRESUPUESTOS + ".PresupuestosSpringData")));

    /**
     * Las entidades y las interfaces Spring Data de movimientos (comercios, movimientos y
     * líneas) solo se usan en su paquete de persistencia.
     */
    @ArchTest
    static final ArchRule solo_la_persistencia_de_movimientos_usa_sus_entidades_y_spring_data =
            noClasses().that().resideOutsideOfPackage(PAQUETE_PERSISTENCIA_MOVIMIENTOS)
                    .should().dependOnClassesThat(resideInAPackage(PAQUETE_PERSISTENCIA_MOVIMIENTOS)
                            .and(simpleNameEndingWith("Entidad").or(simpleNameEndingWith("SpringData"))));

    /**
     * Presupuestos consulta categorías solo a través de su dominio y su puerto; nunca usa sus
     * casos de uso ni sus adaptadores.
     */
    @ArchTest
    static final ArchRule presupuestos_solo_usa_el_dominio_y_el_puerto_de_categorias =
            noClasses().that().resideInAPackage(PAQUETE_PRESUPUESTOS)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.smartkash.finanzas.categorias.aplicacion..",
                            "com.smartkash.finanzas.categorias.adaptadores..");

    /** La dependencia entre áreas va en un solo sentido: categorías no conoce a quienes la usan. */
    @ArchTest
    static final ArchRule categorias_no_depende_de_presupuestos =
            noClasses().that().resideInAPackage(PAQUETE_CATEGORIAS)
                    .should().dependOnClassesThat().resideInAnyPackage(PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS);

    /**
     * Movimientos consulta categorías solo a través de su dominio y su puerto; nunca usa sus
     * casos de uso ni sus adaptadores.
     */
    @ArchTest
    static final ArchRule movimientos_solo_usa_el_dominio_y_el_puerto_de_categorias =
            noClasses().that().resideInAPackage(PAQUETE_MOVIMIENTOS)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.smartkash.finanzas.categorias.aplicacion..",
                            "com.smartkash.finanzas.categorias.adaptadores..");

    /**
     * Los informes solo leen: consultan categorías a través de su dominio y su puerto, y no usan
     * clases de presupuestos, movimientos ni cuentas. Sus datos los obtienen con consultas propias.
     */
    @ArchTest
    static final ArchRule informes_solo_usa_el_dominio_y_el_puerto_de_categorias =
            noClasses().that().resideInAPackage(PAQUETE_INFORMES)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.smartkash.finanzas.categorias.aplicacion..",
                            "com.smartkash.finanzas.categorias.adaptadores..",
                            PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS, PAQUETE_CUENTAS);

    /** Ninguna funcionalidad depende de los informes: son el último eslabón de la cadena. */
    @ArchTest
    static final ArchRule ninguna_funcionalidad_depende_de_los_informes =
            noClasses().that().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_INFORMES);

    /** Las metas de ahorro son independientes: no usan clases de ninguna otra funcionalidad. */
    @ArchTest
    static final ArchRule metas_no_depende_de_otras_funcionalidades =
            noClasses().that().resideInAPackage(PAQUETE_METAS)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_INFORMES);

    /** Ninguna otra funcionalidad usa clases de las metas de ahorro. */
    @ArchTest
    static final ArchRule ninguna_funcionalidad_depende_de_las_metas =
            noClasses().that().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_INFORMES)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_METAS);

    /** Las cuentas no dependen de las demás funcionalidades. */
    @ArchTest
    static final ArchRule cuentas_no_depende_de_otras_funcionalidades =
            noClasses().that().resideInAPackage(PAQUETE_CUENTAS)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS);

    /**
     * Lo único que sugerencias puede usar de categorías y de comercios: sus puertos de lectura y
     * las clases de dominio que esos puertos devuelven. Nada de repositorios con escritura, casos
     * de uso ni adaptadores.
     */
    private static final DescribedPredicate<JavaClass> LECTURA_PERMITIDA_A_SUGERENCIAS =
            name("com.smartkash.finanzas.categorias.puertos.LecturaDeCategorias")
                    .or(name("com.smartkash.finanzas.categorias.dominio.Categoria"))
                    .or(name("com.smartkash.finanzas.categorias.dominio.TipoDeCategoria"))
                    .or(name("com.smartkash.finanzas.movimientos.puertos.LecturaDeComercios"))
                    .or(name("com.smartkash.finanzas.movimientos.dominio.Comercio"))
                    .forSubtype();

    /**
     * Sugerir una categoría es de solo lectura: sugerencias consulta categorías y comercios por
     * sus puertos de lectura y nunca usa sus repositorios, que también escriben.
     */
    @ArchTest
    static final ArchRule sugerencias_lee_categorias_y_comercios_solo_por_sus_puertos_de_lectura =
            noClasses().that().resideInAPackage(PAQUETE_SUGERENCIAS)
                    .should().dependOnClassesThat(resideInAnyPackage(PAQUETE_CATEGORIAS, PAQUETE_MOVIMIENTOS)
                            .and(not(LECTURA_PERMITIDA_A_SUGERENCIAS)));

    /**
     * El dominio, los casos de uso y los puertos de sugerencias no conocen ninguna otra
     * funcionalidad: los adaptadores de lectura son el único puente hacia categorías y comercios.
     */
    @ArchTest
    static final ArchRule el_negocio_de_sugerencias_no_conoce_otras_funcionalidades =
            noClasses().that().resideInAnyPackage(
                            "com.smartkash.finanzas.sugerencias.dominio..",
                            "com.smartkash.finanzas.sugerencias.aplicacion..",
                            "com.smartkash.finanzas.sugerencias.puertos..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_INFORMES, PAQUETE_METAS);

    /** Sugerencias no usa cuentas, presupuestos, informes ni metas. */
    @ArchTest
    static final ArchRule sugerencias_no_depende_de_otras_funcionalidades =
            noClasses().that().resideInAPackage(PAQUETE_SUGERENCIAS)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_PRESUPUESTOS, PAQUETE_INFORMES, PAQUETE_METAS);

    /** Ninguna otra funcionalidad usa clases de sugerencias. */
    @ArchTest
    static final ArchRule ninguna_funcionalidad_depende_de_las_sugerencias =
            noClasses().that().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_INFORMES, PAQUETE_METAS)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_SUGERENCIAS);

    /**
     * El depurador de texto de sugerencias, que quita correos, teléfonos y números largos. Es lo
     * único que el asistente puede usar de sugerencias, para depurar los nombres de categoría
     * antes de enviarlos a un modelo.
     */
    private static final DescribedPredicate<JavaClass> DEPURADOR_DE_TEXTO =
            name("com.smartkash.finanzas.sugerencias.dominio.DepuradorDeTexto").forSubtype();

    /**
     * El asistente solo lee: usa de informes su puerto de lectura y su dominio, y no usa ninguna
     * otra funcionalidad, salvo el depurador de texto de sugerencias.
     */
    @ArchTest
    static final ArchRule asistente_solo_lee_informes_por_su_puerto =
            noClasses().that().resideInAPackage(PAQUETE_ASISTENTE)
                    .should().dependOnClassesThat(resideInAnyPackage(
                            "com.smartkash.finanzas.informes.aplicacion..",
                            "com.smartkash.finanzas.informes.adaptadores..",
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_METAS)
                            .or(resideInAPackage(PAQUETE_SUGERENCIAS).and(not(DEPURADOR_DE_TEXTO))));

    /**
     * El dominio, el caso de uso y los puertos del asistente no usan nada de sugerencias: el
     * depurador solo lo usan los adaptadores que hablan con un modelo.
     */
    @ArchTest
    static final ArchRule el_negocio_del_asistente_no_conoce_sugerencias =
            noClasses().that().resideInAnyPackage(
                            "com.smartkash.finanzas.asistente.dominio..",
                            "com.smartkash.finanzas.asistente.aplicacion..",
                            "com.smartkash.finanzas.asistente.puertos..")
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_SUGERENCIAS);


    /** Ninguna otra funcionalidad usa clases del asistente. */
    @ArchTest
    static final ArchRule ninguna_funcionalidad_depende_del_asistente =
            noClasses().that().resideInAnyPackage(
                            PAQUETE_CUENTAS, PAQUETE_CATEGORIAS, PAQUETE_PRESUPUESTOS, PAQUETE_MOVIMIENTOS,
                            PAQUETE_INFORMES, PAQUETE_METAS, PAQUETE_SUGERENCIAS)
                    .should().dependOnClassesThat().resideInAPackage(PAQUETE_ASISTENTE);
}
