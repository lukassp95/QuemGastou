package br.com.quemgastou.logica

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ConciliadorTest {
    private fun d(dia: Int, mes: Int) = LocalDate.of(2026, mes, dia)
    private fun item(dia: Int, mes: Int, valor: Long, parcela: Int? = null, total: Int? = null) =
        ItemFatura(d(dia, mes), valor, "x", parcela, total)

    @Test fun identificaPorDataEValor() {
        val gastos = listOf(
            Gasto("1", "Ana", 5000, d(3, 11)),
            Gasto("2", "Bruno", 12345, d(5, 11)),
        )
        val r = Conciliador.conciliar(listOf(item(3, 11, 5000), item(5, 11, 12345)), gastos)
        assertEquals(listOf("Ana", "Bruno"), r.itens.map { it.dono })
        assertEquals(mapOf("Ana" to 5000L, "Bruno" to 12345L), r.totaisPorPessoa())
    }

    @Test fun aceitaBancoLancandoDoisDiasDepois() {
        val r = Conciliador.conciliar(listOf(item(7, 11, 5000)), listOf(Gasto("1", "Ana", 5000, d(5, 11))))
        assertEquals("Ana", r.itens[0].dono)
    }

    @Test fun recusaDataMuitoLonge() {
        val r = Conciliador.conciliar(listOf(item(15, 11, 5000)), listOf(Gasto("1", "Ana", 5000, d(5, 11))))
        assertEquals(Status.SEM_DONO, r.itens[0].status)
    }

    @Test fun mesmoValorMesmoDiaDuasPessoasFicaAmbiguo() {
        val gastos = listOf(Gasto("1", "Ana", 3000, d(5, 11)), Gasto("2", "Caio", 3000, d(5, 11)))
        val r = Conciliador.conciliar(listOf(item(5, 11, 3000), item(5, 11, 3000)), gastos)
        assertEquals(listOf(Status.AMBIGUO, Status.AMBIGUO), r.itens.map { it.status })
        assertEquals(setOf("Ana", "Caio"), r.itens[0].candidatos.toSet())
    }

    @Test fun mesmoValorMasSoUmNoDiaExato() {
        // Ana gastou 30 no dia 5, Caio 30 no dia 8. Fatura: dia 5 e dia 8.
        val gastos = listOf(Gasto("1", "Ana", 3000, d(5, 11)), Gasto("2", "Caio", 3000, d(8, 11)))
        val r = Conciliador.conciliar(listOf(item(5, 11, 3000), item(8, 11, 3000)), gastos)
        // os dois servem nas duas linhas (3 dias de folga), mas cada um bate exato em uma
        assertEquals(listOf("Ana", "Caio"), r.itens.map { it.dono })
    }

    @Test fun duasComprasIguaisDaMesmaPessoa() {
        val gastos = listOf(Gasto("1", "Ana", 1000, d(5, 11)), Gasto("2", "Ana", 1000, d(5, 11)))
        val r = Conciliador.conciliar(listOf(item(5, 11, 1000), item(5, 11, 1000)), gastos)
        assertEquals(listOf("Ana", "Ana"), r.itens.map { it.dono })
    }

    @Test fun unicoLiberaOResto() {
        // Linha A só serve para g1 (Ana); linha B serve para g1 ou g2 (Bruno). B deve ficar com Bruno.
        val gastos = listOf(Gasto("1", "Ana", 2000, d(10, 11)), Gasto("2", "Bruno", 2000, d(13, 11)))
        val r = Conciliador.conciliar(listOf(item(8, 11, 2000), item(12, 11, 2000)), gastos)
        assertEquals(listOf("Ana", "Bruno"), r.itens.map { it.dono })
    }

    @Test fun parcelado() {
        val g = Gasto("1", "Duda", 30000, d(20, 9), parcelas = 3)
        val r = Conciliador.conciliar(listOf(item(20, 9, 10000, 3, 3)), listOf(g))
        assertEquals("Duda", r.itens[0].dono)
    }

    @Test fun parceladoComArredondamento() {
        val g = Gasto("1", "Duda", 10000, d(20, 11), parcelas = 3)
        val r = Conciliador.conciliar(listOf(item(20, 11, 3334, 1, 3)), listOf(g))
        assertEquals("Duda", r.itens[0].dono)
    }

    @Test fun ninguemLancou() {
        val r = Conciliador.conciliar(listOf(item(5, 11, 999)), listOf(Gasto("1", "Ana", 5000, d(5, 11))))
        assertEquals(Status.SEM_DONO, r.itens[0].status)
        assertEquals(999L, r.totalSemDono)
        assertEquals(listOf("1"), r.gastosNaoEncontrados.map { it.id })
    }

    @Test fun parceladoComParcelasJaPagas() {
        // Compra de 10x de R$ 100 em 10/08, lançada no app já com 4 pagas.
        val g = Gasto("1", "Duda", 100000, d(10, 8), parcelas = 10, parcelasPagas = 4)
        val r = Conciliador.conciliar(listOf(item(10, 8, 10000, 5, 10)), listOf(g))
        assertEquals("Duda", r.itens[0].dono)
    }

    @Test fun parcelaJaPagaNaoBate() {
        val g = Gasto("1", "Duda", 100000, d(10, 8), parcelas = 10, parcelasPagas = 4)
        val r = Conciliador.conciliar(listOf(item(10, 8, 10000, 3, 10)), listOf(g))
        assertEquals(Status.SEM_DONO, r.itens[0].status)
    }

    @Test fun parcelaPagaComDataDeHoje() {
        // Lançou no app em 05/12 (data errada), fatura mostra a compra de 10/08 parcela 5/10.
        val g = Gasto("1", "Duda", 100000, d(5, 12), parcelas = 10, parcelasPagas = 4)
        val r = Conciliador.conciliar(listOf(item(10, 8, 10000, 5, 10)), listOf(g))
        assertEquals("Duda", r.itens[0].dono)
    }

    @Test fun duasComprasParceladasIguaisPessoasDiferentes() {
        // Mesmo valor e 10x, mas a da Ana já tem 6 pagas -> a 05/10 só pode ser do Bruno.
        val gastos = listOf(
            Gasto("1", "Ana", 100000, d(1, 6), parcelas = 10, parcelasPagas = 6),
            Gasto("2", "Bruno", 100000, d(1, 8), parcelas = 10, parcelasPagas = 4),
        )
        val r = Conciliador.conciliar(listOf(item(1, 8, 10000, 5, 10), item(1, 6, 10000, 7, 10)), gastos)
        assertEquals(listOf("Bruno", "Ana"), r.itens.map { it.dono })
    }
}
