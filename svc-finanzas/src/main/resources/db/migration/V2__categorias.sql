-- Categorías de ingresos y gastos de cada persona.
CREATE TABLE categorias (
    id           uuid         NOT NULL,
    usuario_ref  uuid         NOT NULL,
    tipo         varchar(7)   NOT NULL,
    nombre       varchar(50)  NOT NULL,
    creado_en    timestamptz  NOT NULL DEFAULT now(),
    version      bigint       NOT NULL DEFAULT 0,
    CONSTRAINT pk_categorias PRIMARY KEY (id),
    CONSTRAINT ck_categorias_tipo CHECK (tipo IN ('INGRESO', 'GASTO'))
);

-- No se repite el nombre dentro del mismo tipo, sin importar mayúsculas.
CREATE UNIQUE INDEX idx_categorias_nombre ON categorias (usuario_ref, tipo, lower(nombre));

-- Marca quién recibió sus categorías por defecto, para sembrarlas una sola vez.
CREATE TABLE usuarios_sembrados (
    usuario_ref   uuid         NOT NULL,
    sembrados_en  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_usuarios_sembrados PRIMARY KEY (usuario_ref)
);

COMMENT ON TABLE categorias IS 'Categorías de ingresos y gastos del usuario.';
COMMENT ON COLUMN categorias.usuario_ref IS 'Dueño de la categoría, emitido por el servicio de identidad.';
COMMENT ON COLUMN categorias.version IS 'Bloqueo optimista: evita que dos cambios simultáneos se pisen.';
COMMENT ON TABLE usuarios_sembrados IS 'Usuarios que ya recibieron sus categorías por defecto.';

-- La aplicación solo recibe los permisos que necesita.
GRANT SELECT, INSERT, UPDATE, DELETE ON categorias TO finanzas_app;
GRANT SELECT, INSERT, DELETE ON usuarios_sembrados TO finanzas_app;
