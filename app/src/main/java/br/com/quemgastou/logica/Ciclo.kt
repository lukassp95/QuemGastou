package br.com.quemgastou.logica

import java.time.LocalDate
import java.time.YearMonth

/** Descobre em qual fatura (mês do vencimento) cada compra vai cair. */
object Ciclo {
    /**
     * Ex.: fecha dia 3 e vence dia 10.
     *  - compra em 02/12 -> fatura que vence 10/12 (dezembro)
     *  - compra em 03/12 -> já é o melhor dia, vai para a que vence 10/01 (janeiro)
     * Ex.: fecha dia 28 e vence dia 5: compra em 20/12 -> vence 05/01 (janeiro).
     */
    fun mesDaFatura(compra: LocalDate, diaFechamento: Int, diaVencimento: Int): YearMonth {
        val mesCompra = YearMonth.from(compra)
        val corte = minOf(diaFechamento, mesCompra.lengthOfMonth())
        val mesFechamento = if (compra.dayOfMonth < corte) mesCompra else mesCompra.plusMonths(1)
        return if (diaVencimento <= diaFechamento) mesFechamento.plusMonths(1) else mesFechamento
    }

    /** Mês da fatura de um gasto: o escolhido na mão, o calculado pelo cartão, ou o mês da compra. */
    fun mesDoGasto(g: Gasto, cartao: Cartao?): YearMonth {
        g.mesFatura?.let { return it }
        val f = cartao?.diaFechamento
        val v = cartao?.diaVencimento
        return if (f != null && v != null) mesDaFatura(g.data, f, v) else YearMonth.from(g.data)
    }
}
