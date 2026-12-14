package com.smartkash.asistente.resumenes.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Forma única de escribir las cifras en los textos del resumen, con separadores de Colombia:
 * {@code $1.250.000}, {@code $1.250.000,50} y {@code 34,5}. El redactor, la plantilla y el
 * verificador la comparten, así que una cifra de los hechos siempre se escribe igual.
 */
public final class FormatoDeCifras {

    private static final DecimalFormatSymbols SIMBOLOS = DecimalFormatSymbols.getInstance(Locale.of("es", "CO"));

    private FormatoDeCifras() {
    }

    /** Valor absoluto en pesos; los centavos solo aparecen si no son cero. */
    public static String dinero(BigDecimal valor) {
        BigDecimal absoluto = valor.abs();
        boolean conCentavos = absoluto.stripTrailingZeros().scale() > 0;
        return "$" + formato(conCentavos ? "#,##0.00" : "#,##0").format(absoluto.setScale(2, RoundingMode.HALF_UP));
    }

    /** Valor absoluto de un porcentaje, sin ceros decimales sobrantes y sin el signo {@code %}. */
    public static String porcentaje(BigDecimal valor) {
        return formato("#,##0.##").format(valor.abs());
    }

    private static DecimalFormat formato(String patron) {
        DecimalFormat formato = new DecimalFormat(patron, SIMBOLOS);
        formato.setRoundingMode(RoundingMode.HALF_UP);
        formato.setParseBigDecimal(true);
        return formato;
    }
}
