-- Color e ícono opcionales con los que el frontend pinta cada categoría.

ALTER TABLE categorias
    ADD COLUMN color varchar(7),
    ADD COLUMN icono varchar(30),
    ADD CONSTRAINT ck_categorias_color CHECK (color ~ '^#[0-9A-Fa-f]{6}$'),
    ADD CONSTRAINT ck_categorias_icono CHECK (icono ~ '^[A-Za-z0-9_-]{1,30}$');

COMMENT ON COLUMN categorias.color IS 'Color en hexadecimal (#RRGGBB) con el que el frontend pinta la categoría; opcional.';
COMMENT ON COLUMN categorias.icono IS 'Código del ícono en la biblioteca del frontend; opcional.';

-- Las categorías por defecto ya sembradas reciben el mismo color e ícono que las nuevas.
-- Solo se tocan las de usuarios sembrados y que aún no tengan color ni ícono.
UPDATE categorias c
SET color = v.color, icono = v.icono
FROM (VALUES
          ('INGRESO', 'Salario',        '#2E7D32', 'briefcase'),
          ('INGRESO', 'Inversiones',    '#1565C0', 'trending-up'),
          ('INGRESO', 'Otros Ingresos', '#00897B', 'plus-circle'),
          ('GASTO',   'Seguros',        '#5E35B1', 'shield'),
          ('GASTO',   'Tecnología',     '#3949AB', 'laptop'),
          ('GASTO',   'Mercado',        '#43A047', 'shopping-cart'),
          ('GASTO',   'Aseo',           '#00ACC1', 'spray-can'),
          ('GASTO',   'Ropa',           '#D81B60', 'shirt'),
          ('GASTO',   'Cafetería',      '#6D4C41', 'coffee'),
          ('GASTO',   'Servicios',      '#FB8C00', 'receipt'),
          ('GASTO',   'Mascotas',       '#FDD835', 'dog'),
          ('GASTO',   'Transporte',     '#F4511E', 'bus'),
          ('GASTO',   'Educación',      '#8E24AA', 'graduation-cap')
     ) AS v (tipo, nombre, color, icono)
WHERE c.tipo = v.tipo
  AND c.nombre = v.nombre
  AND c.color IS NULL
  AND c.icono IS NULL
  AND c.usuario_ref IN (SELECT usuario_ref FROM usuarios_sembrados);
