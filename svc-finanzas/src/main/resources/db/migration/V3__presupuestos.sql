-- Presupuestos mensuales por categoría de gasto.

CREATE TABLE presupuestos (
                              id            uuid          NOT NULL,
                              usuario_ref   uuid          NOT NULL,
                              categoria_id  uuid          NOT NULL,
                              mes           date          NOT NULL,
                              limite        numeric(19,2) NOT NULL,
                              creado_en     timestamptz   NOT NULL DEFAULT now(),
                              version       bigint        NOT NULL DEFAULT 0,
                              CONSTRAINT pk_presupuestos PRIMARY KEY (id),
                              CONSTRAINT fk_presupuestos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id),
                              CONSTRAINT uq_presupuestos_categoria_mes UNIQUE (usuario_ref, categoria_id, mes),
                              CONSTRAINT ck_presupuestos_limite CHECK (limite > 0),
                              CONSTRAINT ck_presupuestos_mes CHECK (EXTRACT(DAY FROM mes) = 1)
);

CREATE INDEX idx_presupuestos_usuario_mes ON presupuestos (usuario_ref, mes);
CREATE INDEX idx_presupuestos_categoria ON presupuestos (categoria_id);

COMMENT ON TABLE presupuestos IS 'Presupuesto mensual por categoría de gasto.';
COMMENT ON COLUMN presupuestos.usuario_ref IS 'Propietario, emitido por el servicio de identidad. Sin clave foránea: vive en otra base de datos.';
COMMENT ON COLUMN presupuestos.mes IS 'Primer día del mes al que aplica el presupuesto.';
COMMENT ON COLUMN presupuestos.limite IS 'Importe máximo a gastar en el mes; siempre positivo.';
COMMENT ON COLUMN presupuestos.version IS 'Bloqueo optimista: evita que dos cambios simultáneos se pisen.';

GRANT SELECT, INSERT, UPDATE, DELETE ON presupuestos TO finanzas_app;