-- Metas de ahorro con sus aportes y retiros, y registro de claves de idempotencia del servicio.

CREATE TABLE metas (
    id              uuid           NOT NULL,
    usuario_ref     uuid           NOT NULL,
    nombre          varchar(60)    NOT NULL,
    objetivo        numeric(19,2)  NOT NULL,
    fecha_objetivo  date           NOT NULL,
    estado          varchar(9)     NOT NULL DEFAULT 'ACTIVA',
    creado_en       timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT pk_metas PRIMARY KEY (id),
    CONSTRAINT ck_metas_nombre CHECK (length(btrim(nombre)) > 0),
    CONSTRAINT ck_metas_objetivo CHECK (objetivo > 0),
    CONSTRAINT ck_metas_estado CHECK (estado IN ('ACTIVA', 'CUMPLIDA', 'VENCIDA', 'CANCELADA'))
);

CREATE INDEX idx_metas_usuario ON metas (usuario_ref, fecha_objetivo);

COMMENT ON TABLE metas IS 'Meta de ahorro del usuario. Lo aportado no se guarda: es la suma de sus aportes menos sus retiros.';
COMMENT ON COLUMN metas.usuario_ref IS 'Propietario, emitido por el servicio de identidad. Sin clave foránea: vive en otra base de datos.';
COMMENT ON COLUMN metas.objetivo IS 'Monto que se quiere reunir; siempre positivo.';
COMMENT ON COLUMN metas.estado IS 'Estado tras el último aporte o retiro. La fecha objetivo vencida se evalúa al consultar.';

CREATE TABLE aportes_meta (
    id           uuid           NOT NULL,
    meta_id      uuid           NOT NULL,
    usuario_ref  uuid           NOT NULL,
    tipo         varchar(7)     NOT NULL,
    importe      numeric(19,2)  NOT NULL,
    fecha        date           NOT NULL,
    creado_en    timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT pk_aportes_meta PRIMARY KEY (id),
    CONSTRAINT fk_aportes_meta_meta FOREIGN KEY (meta_id) REFERENCES metas (id) ON DELETE CASCADE,
    CONSTRAINT ck_aportes_meta_tipo CHECK (tipo IN ('APORTE', 'RETIRO')),
    CONSTRAINT ck_aportes_meta_importe CHECK (importe > 0)
);

CREATE INDEX idx_aportes_meta_meta ON aportes_meta (meta_id);

COMMENT ON TABLE aportes_meta IS 'Aportes y retiros de una meta. No se modifican: una corrección es otro movimiento.';
COMMENT ON COLUMN aportes_meta.tipo IS 'APORTE suma a lo aportado; RETIRO resta y nunca puede dejarlo en negativo.';
COMMENT ON COLUMN aportes_meta.importe IS 'Siempre positivo; el sentido lo da el tipo.';

CREATE TABLE idempotencia (
    ambito            varchar(80)   NOT NULL,
    clave             varchar(100)  NOT NULL,
    usuario_ref       uuid,
    hash_solicitud    char(64)      NOT NULL,
    codigo_respuesta  smallint      NOT NULL,
    cuerpo_respuesta  jsonb,
    creado_en         timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT pk_idempotencia PRIMARY KEY (ambito, clave)
);

COMMENT ON TABLE idempotencia IS 'Claves de idempotencia ya procesadas y su respuesta, para devolver lo mismo ante reintentos.';
COMMENT ON COLUMN idempotencia.ambito IS 'Operación protegida, con el recurso al que se aplicó.';
COMMENT ON COLUMN idempotencia.clave IS 'Valor de la cabecera Idempotency-Key.';
COMMENT ON COLUMN idempotencia.hash_solicitud IS 'SHA-256 del contenido de la solicitud; si la misma clave llega con otro contenido se responde 422.';
COMMENT ON COLUMN idempotencia.cuerpo_respuesta IS 'Respuesta devuelta la primera vez.';

GRANT SELECT, INSERT, UPDATE, DELETE ON metas TO finanzas_app;
GRANT SELECT, INSERT, DELETE ON aportes_meta TO finanzas_app;
GRANT SELECT, INSERT, DELETE ON idempotencia TO finanzas_app;
