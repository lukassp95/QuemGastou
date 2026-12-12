package br.com.quemgastou.logica

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ProjecaoTest {
    private val venc = LocalDate.of(2026, 12, 10)
    private fun item(valor: Long, p: Int?, t: Int?, dono: String?) =
        ItemFatura(LocalDate.of(2026, 11, 5), valor, "x", p, t, dono)

    @Test fun projetaProximosMeses() {
        val itens = listOf(
            item(10000, 3, 10, "Ricardo"),   // faltam 7: jan a jul
            item(5000, 1, 2, "Kiki"),        // falta 1: jan
            item(2000, null, null, "Suzy"),  // à vista: não entra
            item(3000, 9, 10, null),         // sem dono, falta 1
        )
        val meses = Projecao.meses(itens, venc)
        assertEquals(7, meses.size)
        val jan = meses.first()
        assertEquals(YearMonth.of(2027, 1), jan.mes)
        assertEquals(mapOf("Ricardo" to 10000L, "Kiki" to 5000L), jan.porPessoa)
        assertEquals(3000L, jan.semDono)
        assertEquals(18000L, jan.total)
        assertEquals(YearMonth.of(2027, 7), meses.last().mes)
        assertEquals(mapOf("Ricardo" to 10000L), meses.last().porPessoa)
    }

    @Test fun restantePorPessoa() {
        val itens = listOf(item(10000, 3, 10, "Ricardo"), item(4000, 5, 6, "Ricardo"), item(5000, 2, 2, "Kiki"))
        val r = Projecao.restante(itens, venc)
        assertEquals(74000L, r["Ricardo"]!!.valor)
        assertEquals(8, r["Ricardo"]!!.parcelas)
        assertEquals(YearMonth.of(2027, 7), r["Ricardo"]!!.ultimoMes)
        assertEquals(null, r["Kiki"]) // última parcela, não falta nada
    }
}
