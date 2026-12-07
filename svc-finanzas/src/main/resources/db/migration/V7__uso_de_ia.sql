-- Contador diario de solicitudes que llegan al proveedor de IA, para la cuota por usuario.

CREATE TABLE uso_ia (
    usuario_ref     uuid         NOT NULL,
    dia             date         NOT NULL,
    contador        integer      NOT NULL,
    actualizado_en  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_uso_ia PRIMARY KEY (usuario_ref, dia),
    CONSTRAINT ck_uso_ia_contador CHECK (contador >= 0)
);

COMMENT ON TABLE uso_ia IS 'Solicitudes al proveedor de IA por usuario y día. Se incrementa con un único INSERT ... ON CONFLICT que nunca supera el límite.';
COMMENT ON COLUMN uso_ia.usuario_ref IS 'Propietario, emitido por el servicio de identidad. Sin clave foránea: vive en otra base de datos.';
COMMENT ON COLUMN uso_ia.dia IS 'Día de la cuota en la zona horaria America/Bogota.';
COMMENT ON COLUMN uso_ia.contador IS 'Solicitudes concedidas ese día; solo cuentan las que se envían al proveedor.';

GRANT SELECT, INSERT, UPDATE ON uso_ia TO finanzas_app;
