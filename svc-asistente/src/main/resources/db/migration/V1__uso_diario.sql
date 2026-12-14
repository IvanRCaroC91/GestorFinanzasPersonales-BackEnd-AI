-- Contador diario de solicitudes que llegan al proveedor de IA, por usuario, fecha y funcion.

CREATE TABLE uso_diario (
    usuario_ref     uuid         NOT NULL,
    fecha           date         NOT NULL,
    funcion         varchar(40)  NOT NULL,
    solicitudes     integer      NOT NULL,
    CONSTRAINT pk_uso_diario PRIMARY KEY (usuario_ref, fecha, funcion),
    CONSTRAINT ck_uso_diario_solicitudes CHECK (solicitudes >= 0)
);

COMMENT ON TABLE uso_diario IS 'Solicitudes al proveedor de IA por usuario, dia y funcion. Se incrementa con un unico INSERT ... ON CONFLICT que nunca supera el limite.';
COMMENT ON COLUMN uso_diario.usuario_ref IS 'Propietario, emitido por el servicio de identidad. Sin clave foranea: vive en otra base de datos.';
COMMENT ON COLUMN uso_diario.fecha IS 'Dia de la cuota en la zona horaria America/Bogota.';
COMMENT ON COLUMN uso_diario.funcion IS 'Funcion de IA que consume la cuota, por ejemplo SUGERENCIA.';
COMMENT ON COLUMN uso_diario.solicitudes IS 'Solicitudes concedidas ese dia para la funcion; solo cuentan las que llegan al proveedor.';

GRANT SELECT, INSERT, UPDATE ON uso_diario TO asistente_app;
