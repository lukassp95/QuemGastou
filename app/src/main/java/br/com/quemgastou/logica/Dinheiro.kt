package br.com.quemgastou.logica

import java.math.RoundingMode
import kotlin.math.abs

object Dinheiro {
    /** Aceita "1.234,56", "1234,56", "1234.56" ou "12". Retorna centavos, ou null se inválido. */
    fun lerCentavos(texto: String): Long? {
        var t = texto.trim().replace("R$", "").replace(" ", "")
        if (t.isEmpty()) return null
        if (t.contains(',')) t = t.replace(".", "").replace(',', '.')
        val v = t.toBigDecimalOrNull() ?: return null
        if (v.signum() < 0) return null
        return v.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    fun formatar(centavos: Long): String {
        val a = abs(centavos)
        val reais = (a / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val cent = (a % 100).toString().padStart(2, '0')
        return (if (centavos < 0) "-" else "") + "R$ $reais,$cent"
    }
}
