package br.com.quemgastou.logica

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CicloTest {
    private fun d(dia: Int, mes: Int, ano: Int = 2026) = LocalDate.of(ano, mes, dia)

    @Test fun fechaDia3VenceDia10() {
        assertEquals(YearMonth.of(2026, 12), Ciclo.mesDaFatura(d(2, 12), 3, 10))
        assertEquals(YearMonth.of(2027, 1), Ciclo.mesDaFatura(d(3, 12), 3, 10)) // melhor dia
        assertEquals(YearMonth.of(2027, 1), Ciclo.mesDaFatura(d(25, 12), 3, 10))
    }

    @Test fun fechaDia28VenceDia5() {
        assertEquals(YearMonth.of(2027, 1), Ciclo.mesDaFatura(d(20, 12), 28, 5))
        assertEquals(YearMonth.of(2027, 2), Ciclo.mesDaFatura(d(29, 12), 28, 5))
    }

    @Test fun fechamentoDia31EmFevereiro() {
        assertEquals(YearMonth.of(2027, 3), Ciclo.mesDaFatura(d(27, 2, 2027), 31, 8))
        assertEquals(YearMonth.of(2027, 4), Ciclo.mesDaFatura(d(28, 2, 2027), 31, 8)) // 28/02 é o fechamento
    }

    @Test fun escolhaManualVence() {
        val c = Cartao("c", "C", diaFechamento = 3, diaVencimento = 10)
        val g = Gasto("1", "Ana", 100, d(2, 12), mesFatura = YearMonth.of(2027, 1))
        assertEquals(YearMonth.of(2027, 1), Ciclo.mesDoGasto(g, c))
        assertEquals(YearMonth.of(2026, 12), Ciclo.mesDoGasto(g.copy(mesFatura = null), c))
        assertEquals(YearMonth.of(2026, 12), Ciclo.mesDoGasto(g.copy(mesFatura = null), Cartao("c", "C")))
    }

    @Test fun lerDatasDoCabecalho() {
        val texto = """
            Resumo da fatura
            Data de vencimento: 10/12/2026
            Fechamento em 03/12
            Melhor dia de compra: 03
        """.trimIndent()
        val i = LeitorFatura.info(texto)
        assertEquals(d(10, 12), i.vencimento)
        assertEquals(3, i.diaFechamento)
        val i2 = LeitorFatura.info("Vencimento 05/01/27 ... Data do fechamento 28/12")
        assertEquals(d(5, 1, 2027), i2.vencimento)
        assertEquals(28, i2.diaFechamento)
    }
}
