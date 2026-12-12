package br.com.quemgastou.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LeitorFaturaTest {
    private val venc = LocalDate.of(2026, 1, 10)

    @Test fun lerFaturaSimples() {
        val texto = """
            RESUMO DA FATURA
            Total da fatura                        R$ 1.234,56
            28/11  PAGAMENTO RECEBIDO              -500,00
            15/12  MERCADO EXTRA                   123,45
            20/12  LOJA X PARC 02/03               100,00
            02/01  POSTO SHELL                     R$ 80,00
            03/01  ESTORNO LOJA Y                  50,00 -
            05 JAN UBER *TRIP                      23,90
            07/01  AMAZON US$ 10,00                52,30
        """.trimIndent()
        val itens = LeitorFatura.ler(texto, venc)
        assertEquals(listOf(12345L, 10000L, 8000L, 2390L, 5230L), itens.map { it.valorCentavos })
        assertEquals(LocalDate.of(2025, 12, 15), itens[0].data) // ano anterior ao vencimento
        assertEquals(LocalDate.of(2026, 1, 2), itens[2].data)
        assertEquals("LOJA X", itens[1].descricao)
        assertEquals(2, itens[1].parcela)
        assertEquals(3, itens[1].totalParcelas)
        assertNull(itens[0].parcela)
    }

    @Test fun duasColunasNaMesmaLinha() {
        val itens = LeitorFatura.ler("15/12 PADARIA 12,00   16/12 FARMACIA 45,90", venc)
        assertEquals(listOf(1200L, 4590L), itens.map { it.valorCentavos })
    }

    @Test fun dinheiro() {
        assertEquals(123456L, Dinheiro.lerCentavos("1.234,56"))
        assertEquals(1250L, Dinheiro.lerCentavos("12,5"))
        assertEquals(1200L, Dinheiro.lerCentavos("12"))
        assertEquals("R$ 1.234,56", Dinheiro.formatar(123456))
        assertEquals("R$ 0,05", Dinheiro.formatar(5))
    }
}
