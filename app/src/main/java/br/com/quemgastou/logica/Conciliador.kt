package br.com.quemgastou.logica

import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max

/**
 * Cruza as linhas da fatura com os gastos lançados e descobre o dono de cada uma.
 *
 * Regras:
 *  - O valor tem que bater (no parcelado, o valor da parcela, com 1 centavo de folga por arredondamento).
 *  - A data pode diferir em até [TOLERANCIA_DIAS] dias (o banco às vezes lança depois).
 *  - Cada gasto só pode ser usado uma vez por fatura.
 *  - Se só um gasto serve, ele é o dono. Se vários servem mas são da mesma pessoa, também.
 *  - Se servem gastos de pessoas diferentes, fica AMBIGUO para o titular escolher.
 */
object Conciliador {
    const val TOLERANCIA_DIAS = 3L
    /** Distância usada quando só valor e número da parcela batem (data diferente). */
    private const val SO_PARCELA = 30L

    private data class Candidato(val gasto: Gasto, val dias: Long)

    fun conciliar(itens: List<ItemFatura>, gastos: List<Gasto>): Resultado {
        val candidatos = itens.map { item ->
            gastos.mapNotNull { g -> distancia(item, g)?.let { Candidato(g, it) } }.sortedBy { it.dias }
        }
        val escolhido = arrayOfNulls<Gasto>(itens.size)
        val usados = HashSet<String>()
        fun livres(i: Int) = candidatos[i].filter { it.gasto.id !in usados }

        while (true) {
            // 1º: linhas com um único gasto possível
            val unico = itens.indices.firstOrNull { escolhido[it] == null && livres(it).size == 1 }
            if (unico != null) {
                val g = livres(unico).first().gasto
                escolhido[unico] = g; usados += g.id
                continue
            }
            // 2º: vários gastos possíveis, mas todos da mesma pessoa -> pega o de data mais próxima
            val mesmaPessoa = itens.indices.firstOrNull { i ->
                escolhido[i] == null && livres(i).let { l -> l.isNotEmpty() && l.map { it.gasto.pessoa }.toSet().size == 1 }
            }
            if (mesmaPessoa != null) {
                val g = livres(mesmaPessoa).first().gasto
                escolhido[mesmaPessoa] = g; usados += g.id
                continue
            }
            // 3º: um único gasto com data exata, e esse gasto não é exato para nenhuma outra linha
            val exato = itens.indices.firstNotNullOfOrNull { i ->
                if (escolhido[i] != null) return@firstNotNullOfOrNull null
                val exatos = livres(i).filter { it.dias == 0L }
                if (exatos.size != 1) return@firstNotNullOfOrNull null
                val g = exatos.first().gasto
                val disputado = itens.indices.any { j ->
                    j != i && escolhido[j] == null && livres(j).any { it.gasto.id == g.id && it.dias == 0L }
                }
                if (disputado) null else i to g
            }
            if (exato != null) {
                escolhido[exato.first] = exato.second; usados += exato.second.id
                continue
            }
            break
        }

        val emDuvida = HashSet<String>()
        val resultado = itens.mapIndexed { i, item ->
            val g = escolhido[i]
            when {
                g != null -> item.copy(dono = g.pessoa, gastoId = g.id, status = Status.IDENTIFICADO, candidatos = emptyList())
                livres(i).isNotEmpty() -> {
                    val l = livres(i)
                    emDuvida += l.map { it.gasto.id }
                    item.copy(dono = null, status = Status.AMBIGUO, candidatos = l.map { it.gasto.pessoa }.distinct())
                }
                else -> item.copy(dono = null, status = Status.SEM_DONO, candidatos = emptyList())
            }
        }

        val naoEncontrados = if (itens.isEmpty()) emptyList() else {
            val inicio = itens.minOf { it.data }.minusDays(TOLERANCIA_DIAS)
            val fim = itens.maxOf { it.data }
            gastos.filter {
                it.id !in usados && it.id !in emDuvida && it.parcelas == 1 &&
                    !it.data.isBefore(inicio) && !it.data.isAfter(fim)
            }
        }
        return Resultado(resultado, naoEncontrados)
    }

    /** A linha da fatura pode ser deste gasto? */
    fun compativel(item: ItemFatura, g: Gasto): Boolean = distancia(item, g) != null

    /** Distância em dias entre a linha e o gasto, ou null se não são compatíveis. */
    private fun distancia(item: ItemFatura, g: Gasto): Long? {
        if (g.parcelas <= 1) {
            if (item.totalParcelas != null) return null
            if (item.valorCentavos != g.valorCentavos) return null
            return dias(item, g, 0).takeIf { it <= TOLERANCIA_DIAS }
        }
        if (item.totalParcelas != null && item.totalParcelas != g.parcelas) return null
        // Parcela que já estava paga antes de lançar no app não pode ser desta pessoa de novo.
        if (item.parcela != null && item.parcela <= g.parcelasPagas) return null
        val valorParcela = g.valorCentavos / g.parcelas
        if (abs(item.valorCentavos - valorParcela) > max(1, g.parcelas - 1)) return null
        // A data lançada pode ser a da compra, a do mês da parcela, ou a de quando
        // foi lançado no app já com parcelas pagas. Aceita as três.
        val meses = item.parcela
            ?.let { listOf(0, it - 1, it - 1 - g.parcelasPagas).filter { m -> m >= 0 }.distinct() }
            ?: (0 until g.parcelas).toList()
        val melhor = meses.minOf { dias(item, g, it) }
        if (melhor <= TOLERANCIA_DIAS) return melhor
        // Valor + "05/10" batendo já é bem forte, mesmo se a data foi digitada diferente.
        return if (item.parcela != null && item.totalParcelas == g.parcelas) SO_PARCELA else null
    }

    private fun dias(item: ItemFatura, g: Gasto, mesesDepois: Int): Long =
        abs(ChronoUnit.DAYS.between(g.data.plusMonths(mesesDepois.toLong()), item.data))
}
