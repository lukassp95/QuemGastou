package br.com.quemgastou.logica

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ParcelamentoTest {
    private fun d(dia: Int, mes: Int, ano: Int = 2026) = LocalDate.of(ano, mes, dia)
    private var n = 0
    private val id = { "auto${++n}" }

    @Test fun ricardoFicaComAsProximasParcelas() {
        // Dezembro: parcela 1/10 que ninguém lançou
        val dez = Conciliador.conciliar(listOf(ItemFatura(d(20, 11), 15000, "LOJA TV", 1, 10)), emptyList())
        assertEquals(Status.SEM_DONO, dez.itens[0].status)
        val m = Parcelamento.definirDono(dez.itens, 0, "Ricardo", emptyList(), id)
        assertEquals(1, m.gastos.size)
        assertEquals(0, m.gastos[0].parcelasPagas)

        // Janeiro: banco mostra a data original da compra, parcela 2/10
        val jan = Conciliador.conciliar(listOf(ItemFatura(d(20, 11), 15000, "LOJA TV", 2, 10)), m.gastos)
        assertEquals("Ricardo", jan.itens[0].dono)
        // Fevereiro: banco mostra a data do mês da parcela, 3/10
        val fev = Conciliador.conciliar(listOf(ItemFatura(d(20, 1, 2027), 15000, "LOJA TV", 3, 10)), m.gastos)
        assertEquals("Ricardo", fev.itens[0].dono)
        // Última parcela ainda é dele
        val ult = Conciliador.conciliar(listOf(ItemFatura(d(20, 11), 15000, "LOJA TV", 10, 10)), m.gastos)
        assertEquals("Ricardo", ult.itens[0].dono)
    }

    @Test fun parcelaNoMeioJaContaAsAnteriores() {
        val itens = listOf(ItemFatura(d(5, 9), 8000, "CELULAR", 4, 10))
        val m = Parcelamento.definirDono(itens, 0, "Catiele", emptyList(), id)
        assertEquals(3, m.gastos[0].parcelasPagas)
        val prox = Conciliador.conciliar(listOf(ItemFatura(d(5, 9), 8000, "CELULAR", 5, 10)), m.gastos)
        assertEquals("Catiele", prox.itens[0].dono)
    }

    @Test fun trocarDonoTrocaOParcelamento() {
        val itens = listOf(ItemFatura(d(5, 9), 8000, "CELULAR", 1, 10))
        val m1 = Parcelamento.definirDono(itens, 0, "Kiki", emptyList(), id)
        val m2 = Parcelamento.definirDono(m1.itens, 0, "Suzy", m1.gastos, id)
        assertEquals(1, m2.gastos.size)
        assertEquals("Suzy", m2.gastos[0].pessoa)
    }

    @Test fun ultimaParcelaOuAVistaNaoCriaNada() {
        val itens = listOf(ItemFatura(d(5, 9), 8000, "CELULAR", 10, 10), ItemFatura(d(6, 9), 999, "PADARIA"))
        val m1 = Parcelamento.definirDono(itens, 0, "Kiki", emptyList(), id)
        val m2 = Parcelamento.definirDono(m1.itens, 1, "Kiki", m1.gastos, id)
        assertEquals(0, m2.gastos.size)
        assertEquals(listOf("Kiki", "Kiki"), m2.itens.map { it.dono })
    }

    @Test fun seAPessoaJaTinhaLancadoUsaOGastoDela() {
        val lancado = Gasto("g1", "Ricardo", 150000, d(20, 11), parcelas = 10)
        val outro = Gasto("g2", "Kiki", 150000, d(20, 11), parcelas = 10)
        val r = Conciliador.conciliar(listOf(ItemFatura(d(20, 11), 15000, "LOJA", 1, 10)), listOf(lancado, outro))
        assertEquals(Status.AMBIGUO, r.itens[0].status)
        val m = Parcelamento.definirDono(r.itens, 0, "Ricardo", listOf(lancado, outro), id)
        assertEquals(2, m.gastos.size)
        assertEquals("g1", m.itens[0].gastoId)
    }
}
