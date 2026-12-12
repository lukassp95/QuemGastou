package br.com.quemgastou.logica

import java.time.LocalDate
import java.time.YearMonth

/** Um cartão de crédito, com as pessoas que usam e os dias do ciclo. */
data class Cartao(
    val id: String,
    val nome: String,
    val pessoas: List<String> = emptyList(),
    /** Melhor dia de compra: comprando a partir deste dia, vai para a próxima fatura. */
    val diaFechamento: Int? = null,
    val diaVencimento: Int? = null,
)

/** Um gasto lançado por uma pessoa no app. Valores sempre em centavos. */
data class Gasto(
    val id: String,
    val pessoa: String,
    val valorCentavos: Long,
    val data: LocalDate,
    val parcelas: Int = 1,
    val descricao: String = "",
    /** Parcelas que já foram pagas antes de lançar no app (ex.: 4 de 10). */
    val parcelasPagas: Int = 0,
    /** Criado sozinho pelo app quando o dono de uma parcela foi escolhido na fatura. */
    val automatico: Boolean = false,
    val cartaoId: String = "",
    /** Mês da fatura escolhido na mão. Se null, o app calcula pelo fechamento do cartão. */
    val mesFatura: YearMonth? = null,
)

enum class Status {
    /** O app achou o dono sozinho. */
    IDENTIFICADO,
    /** Mais de uma pessoa lançou um gasto compatível. */
    AMBIGUO,
    /** Ninguém lançou esse gasto. */
    SEM_DONO,
    /** O titular escolheu o dono na mão. */
    MANUAL,
}

/** Uma linha da fatura do banco. */
data class ItemFatura(
    val data: LocalDate,
    val valorCentavos: Long,
    val descricao: String,
    val parcela: Int? = null,
    val totalParcelas: Int? = null,
    val dono: String? = null,
    val gastoId: String? = null,
    val status: Status = Status.SEM_DONO,
    val candidatos: List<String> = emptyList(),
)

data class Resultado(
    val itens: List<ItemFatura>,
    /** Gastos lançados que não apareceram na fatura (podem cair na próxima). */
    val gastosNaoEncontrados: List<Gasto>,
) {
    fun totaisPorPessoa(): Map<String, Long> = totais(itens)
    val totalSemDono: Long get() = itens.filter { it.dono == null }.sumOf { it.valorCentavos }

    companion object {
        fun totais(itens: List<ItemFatura>): Map<String, Long> =
            itens.filter { it.dono != null }
                .groupBy { it.dono!! }
                .mapValues { (_, l) -> l.sumOf { it.valorCentavos } }
    }
}
