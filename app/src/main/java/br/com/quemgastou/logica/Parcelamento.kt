package br.com.quemgastou.logica

/**
 * Quando o dono de uma linha da fatura é escolhido na mão e ela é uma parcela
 * (ex.: 1/10) que ninguém tinha lançado, cria sozinho o gasto parcelado dessa pessoa.
 * Assim as próximas parcelas (2/10, 3/10...) já são identificadas automaticamente
 * até a última.
 */
object Parcelamento {
    data class Mudanca(val itens: List<ItemFatura>, val gastos: List<Gasto>)

    fun definirDono(
        itens: List<ItemFatura>,
        indice: Int,
        dono: String,
        gastos: List<Gasto>,
        novoId: () -> String,
        cartaoId: String = "",
    ): Mudanca {
        val item = itens[indice]
        var novosGastos = gastos
        val vinculado = gastos.firstOrNull { it.id == item.gastoId }
        val gastoId: String?

        if (vinculado != null && vinculado.automatico) {
            // Trocou o dono de novo: o parcelamento automático passa para a nova pessoa.
            novosGastos = gastos.map { if (it.id == vinculado.id) it.copy(pessoa = dono) else it }
            gastoId = vinculado.id
        } else if (vinculado != null && vinculado.pessoa == dono) {
            gastoId = vinculado.id
        } else {
            val total = item.totalParcelas
            val parcela = item.parcela
            val existente = gastos.firstOrNull { it.pessoa == dono && Conciliador.compativel(item, it) }
            gastoId = when {
                existente != null -> existente.id
                total != null && parcela != null && parcela < total -> {
                    val novo = Gasto(
                        id = novoId(),
                        pessoa = dono,
                        valorCentavos = item.valorCentavos * total,
                        data = item.data,
                        parcelas = total,
                        descricao = item.descricao,
                        parcelasPagas = parcela - 1,
                        automatico = true,
                        cartaoId = cartaoId,
                    )
                    novosGastos = gastos + novo
                    novo.id
                }
                else -> null
            }
        }

        val novosItens = itens.toMutableList()
        novosItens[indice] = item.copy(dono = dono, status = Status.MANUAL, gastoId = gastoId)
        return Mudanca(novosItens, novosGastos)
    }
}
