-- Comercios, movimientos (ingresos y gastos) y líneas de producto de los gastos.

CREATE TABLE comercios (
    id            uuid          NOT NULL,
    usuario_ref   uuid          NOT NULL,
    nombre        varchar(100)  NOT NULL,
    categoria_id  uuid          NOT NULL,
    creado_en     timestamptz   NOT NULL DEFAULT now(),
    version       bigint        NOT NULL DEFAULT 0,
    CONSTRAINT pk_comercios PRIMARY KEY (id),
    CONSTRAINT fk_comercios_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT ck_comercios_nombre CHECK (length(btrim(nombre)) > 0)
);

-- Un comercio por nombre y usuario, sin importar mayúsculas.
CREATE UNIQUE INDEX uq_comercios_nombre ON comercios (usuario_ref, lower(nombre));
CREATE INDEX idx_comercios_categoria ON comercios (categoria_id);

CREATE TABLE movimientos (
    id                uuid           NOT NULL,
    usuario_ref       uuid           NOT NULL,
    tipo              varchar(22)    NOT NULL,
    categoria_id      uuid,
    comercio_id       uuid,
    importe           numeric(19,2)  NOT NULL,
    fecha             date           NOT NULL,
    descripcion       varchar(140)   NOT NULL,
    notas             varchar(500),
    estado            varchar(9)     NOT NULL DEFAULT 'EFECTIVO',
    motivo_anulacion  varchar(200),
    origen            varchar(13)    NOT NULL DEFAULT 'MANUAL',
    creado_en         timestamptz    NOT NULL DEFAULT now(),
    actualizado_en    timestamptz    NOT NULL DEFAULT now(),
    version           bigint         NOT NULL DEFAULT 0,
    CONSTRAINT pk_movimientos PRIMARY KEY (id),
    CONSTRAINT fk_movimientos_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT fk_movimientos_comercio FOREIGN KEY (comercio_id) REFERENCES comercios (id) ON DELETE RESTRICT,
    CONSTRAINT ck_movimientos_tipo CHECK (tipo IN ('INGRESO', 'GASTO')),
    CONSTRAINT ck_movimientos_importe CHECK (importe > 0 AND importe <= 999999999999.99),
    CONSTRAINT ck_movimientos_estado CHECK (estado IN ('EFECTIVO', 'PENDIENTE', 'ANULADO')),
    CONSTRAINT ck_movimientos_origen CHECK (origen IN ('MANUAL', 'RECURRENTE', 'DEUDA', 'FACTURA', 'TRANSFERENCIA')),
    CONSTRAINT ck_movimientos_categoria CHECK ((tipo = 'INGRESO') = (categoria_id IS NOT NULL)),
    CONSTRAINT ck_movimientos_comercio CHECK (comercio_id IS NULL OR tipo = 'GASTO'),
    CONSTRAINT ck_movimientos_anulacion CHECK ((estado = 'ANULADO') = (motivo_anulacion IS NOT NULL))
);

CREATE INDEX idx_movimientos_usuario_fecha ON movimientos (usuario_ref, fecha DESC, creado_en DESC);
CREATE INDEX idx_movimientos_usuario_categoria_fecha ON movimientos (usuario_ref, categoria_id, fecha)
    WHERE estado = 'EFECTIVO';
CREATE INDEX idx_movimientos_usuario_comercio_fecha ON movimientos (usuario_ref, comercio_id, fecha)
    WHERE comercio_id IS NOT NULL;
CREATE INDEX idx_movimientos_comercio ON movimientos (comercio_id) WHERE comercio_id IS NOT NULL;
CREATE INDEX idx_movimientos_categoria ON movimientos (categoria_id) WHERE categoria_id IS NOT NULL;

CREATE TABLE lineas_movimiento (
    id             uuid           NOT NULL,
    usuario_ref    uuid           NOT NULL,
    movimiento_id  uuid           NOT NULL,
    numero         smallint       NOT NULL,
    descripcion    varchar(200)   NOT NULL,
    cantidad       numeric(12,3)  NOT NULL DEFAULT 1,
    valor_total    numeric(19,2)  NOT NULL,
    categoria_id   uuid           NOT NULL,
    CONSTRAINT pk_lineas_movimiento PRIMARY KEY (id),
    CONSTRAINT fk_lineas_movimiento_movimiento FOREIGN KEY (movimiento_id) REFERENCES movimientos (id) ON DELETE CASCADE,
    CONSTRAINT fk_lineas_movimiento_categoria FOREIGN KEY (categoria_id) REFERENCES categorias (id) ON DELETE RESTRICT,
    CONSTRAINT uq_lineas_movimiento_numero UNIQUE (movimiento_id, numero),
    CONSTRAINT ck_lineas_movimiento_numero CHECK (numero > 0),
    CONSTRAINT ck_lineas_movimiento_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_lineas_movimiento_valor_total CHECK (valor_total > 0)
);

CREATE INDEX idx_lineas_movimiento_usuario_categoria ON lineas_movimiento (usuario_ref, categoria_id);
CREATE INDEX idx_lineas_movimiento_categoria ON lineas_movimiento (categoria_id);

COMMENT ON TABLE comercios IS 'Comercios del usuario con su categoría de gasto por defecto.';
COMMENT ON COLUMN comercios.categoria_id IS 'Categoría que se propone a las líneas de sus compras; cambiarla no modifica los gastos ya registrados.';
COMMENT ON TABLE movimientos IS 'Ingresos y gastos del usuario; única fuente de los totales.';
COMMENT ON COLUMN movimientos.categoria_id IS 'Categoría del ingreso; en el gasto la categoría está en cada línea.';
COMMENT ON COLUMN movimientos.importe IS 'Importe positivo; en el gasto es la suma de sus líneas.';
COMMENT ON COLUMN movimientos.fecha IS 'Fecha contable en la zona horaria de Bogotá.';
COMMENT ON COLUMN movimientos.notas IS 'Notas libres de la persona; dato personal.';
COMMENT ON COLUMN movimientos.version IS 'Bloqueo optimista: evita que dos cambios simultáneos se pisen.';
COMMENT ON TABLE lineas_movimiento IS 'Productos de un gasto, cada uno con su categoría.';
COMMENT ON COLUMN lineas_movimiento.usuario_ref IS 'Copia del dueño del gasto para filtrar sin unir tablas.';
COMMENT ON COLUMN lineas_movimiento.valor_total IS 'Valor de la línea con impuestos incluidos.';

GRANT SELECT, INSERT, UPDATE, DELETE ON comercios TO finanzas_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON movimientos TO finanzas_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON lineas_movimiento TO finanzas_app;
