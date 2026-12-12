package br.com.quemgastou.logica

import java.time.LocalDate
import java.time.YearMonth

/**
 * Previsão dos próximos meses a partir das parcelas de uma fatura.
 * Ex.: na fatura de dezembro aparece "LOJA 03/10" do Ricardo -> as parcelas 4 a 10
 * vão cair de janeiro a julho, no mesmo valor.
 */
object Projecao {
    data class Mes(val mes: YearMonth, val porPessoa: Map<String, Long>, val semDono: Long) {
        val total: Long get() = porPessoa.values.sum() + semDono
    }

    data class Restante(val valor: Long, val parcelas: Int, val ultimoMes: YearMonth)

    /** Quanto cada pessoa ainda vai pagar, mês a mês, depois desta fatura. */
    fun meses(itens: List<ItemFatura>, vencimento: LocalDate): List<Mes> {
        val base = YearMonth.from(vencimento)
        val porMes = sortedMapOf<YearMonth, MutableMap<String?, Long>>()
        for (item in itens) {
            val p = item.parcela ?: continue
            val t = item.totalParcelas ?: continue
            for (k in 1..(t - p)) {
                val m = porMes.getOrPut(base.plusMonths(k.toLong())) { mutableMapOf() }
                m[item.dono] = (m[item.dono] ?: 0L) + item.valorCentavos
            }
        }
        return porMes.map { (mes, m) ->
            Mes(
                mes = mes,
                porPessoa = m.filterKeys { it != null }.mapKeys { it.key!! },
                semDono = m[null] ?: 0L,
            )
        }
    }

    /** Total que ainda falta de cada pessoa (chave null = sem dono). */
    fun restante(itens: List<ItemFatura>, vencimento: LocalDate): Map<String?, Restante> {
        val base = YearMonth.from(vencimento)
        return itens.filter { it.parcela != null && it.totalParcelas != null && it.parcela < it.totalParcelas }
            .groupBy { it.dono }
            .mapValues { (_, lista) ->
                Restante(
                    valor = lista.sumOf { it.valorCentavos * (it.totalParcelas!! - it.parcela!!) },
                    parcelas = lista.sumOf { it.totalParcelas!! - it.parcela!! },
                    ultimoMes = lista.maxOf { base.plusMonths((it.totalParcelas!! - it.parcela!!).toLong()) },
                )
            }
    }
}
