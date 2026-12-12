package br.com.quemgastou.logica

import java.time.LocalDate

/**
 * Lê o texto extraído do PDF da fatura e devolve os lançamentos.
 *
 * Reconhece linhas no formato mais comum dos bancos brasileiros:
 *   "12/11  MERCADO EXTRA          123,45"
 *   "12/11/2026  LOJA X  PARC 02/03  100,00"
 *   "12 NOV  POSTO SHELL           R$ 80,00"
 * Ignora pagamentos, créditos/estornos (valores negativos) e linhas de total.
 */
object LeitorFatura {
    private const val VALOR = """(-\s*)?(?:R\$\s*)?(-?\d{1,3}(?:\.\d{3})*,\d{2})(\s*-)?"""
    private val LINHA_NUM = Regex(
        """^\s*(\d{1,2})[/.](\d{1,2})(?:[/.](\d{2,4}))?\s+(.+?)\s+$VALOR\s*$"""
    )
    private val MESES = listOf("JAN", "FEV", "MAR", "ABR", "MAI", "JUN", "JUL", "AGO", "SET", "OUT", "NOV", "DEZ")
    private val LINHA_MES = Regex(
        """^\s*(\d{1,2})\s+(JAN|FEV|MAR|ABR|MAI|JUN|JUL|AGO|SET|OUT|NOV|DEZ)[A-Z]*\.?\s+(.+?)\s+$VALOR\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val PARCELA = Regex(
        """\s*(?:PARC(?:ELA)?\.?\s*)?(\d{1,2})\s*(?:/|DE)\s*(\d{1,2})\s*$""",
        RegexOption.IGNORE_CASE,
    )
    /** Quando o PDF tem duas colunas lado a lado, separa "... 10,00 13/11 ..." em duas linhas. */
    private val DUAS_COLUNAS = Regex("""(?<=,\d{2})\s+(?=\d{1,2}/\d{1,2}\s)""")
    private val IGNORAR = listOf("PAGAMENTO", "SALDO ANTERIOR", "TOTAL DA FATURA", "TOTAL DE", "SUBTOTAL", "VALOR TOTAL")

    /** Datas do cartão que aparecem no cabeçalho da fatura. */
    data class Info(val vencimento: LocalDate?, val diaFechamento: Int?)

    private val VENC = Regex("""VENCIMENTO[^0-9]{0,40}?(\d{1,2})[/.](\d{1,2})[/.](\d{2,4})""", RegexOption.IGNORE_CASE)
    private val FECH = Regex("""FECHAMENTO[^0-9]{0,40}?(\d{1,2})[/.](\d{1,2})""", RegexOption.IGNORE_CASE)
    private val MELHOR = Regex("""MELHOR\s+DIA\s+(?:DE|PARA)\s+(?:COMPRA|COMPRAR)[^0-9]{0,20}?(\d{1,2})\b""", RegexOption.IGNORE_CASE)

    fun info(texto: String): Info {
        val venc = VENC.find(texto)?.let { m ->
            val (d, mm, a) = m.destructured
            runCatching { LocalDate.of(a.toInt().let { if (it < 100) 2000 + it else it }, mm.toInt(), d.toInt()) }.getOrNull()
        }
        val dia = MELHOR.find(texto)?.groupValues?.get(1)?.toInt()
            ?: FECH.find(texto)?.groupValues?.get(1)?.toInt()
        return Info(venc, dia?.takeIf { it in 1..31 })
    }

    fun ler(texto: String, vencimento: LocalDate): List<ItemFatura> =
        texto.lines()
            .flatMap { it.split(DUAS_COLUNAS) }
            .mapNotNull { lerLinha(it, vencimento) }

    fun lerLinha(linha: String, vencimento: LocalDate): ItemFatura? {
        val dia: Int
        val mes: Int
        var ano: Int? = null
        val desc: String
        val negativo: Boolean
        val valorTxt: String

        val m1 = LINHA_NUM.find(linha)
        val m2 = if (m1 == null) LINHA_MES.find(linha) else null
        when {
            m1 != null -> {
                val g = m1.groupValues
                dia = g[1].toInt(); mes = g[2].toInt()
                ano = g[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
                desc = g[4]
                negativo = g[5].isNotBlank() || g[6].startsWith("-") || g[7].isNotBlank()
                valorTxt = g[6]
            }
            m2 != null -> {
                val g = m2.groupValues
                dia = g[1].toInt(); mes = MESES.indexOf(g[2].uppercase()) + 1
                desc = g[3]
                negativo = g[4].isNotBlank() || g[5].startsWith("-") || g[6].isNotBlank()
                valorTxt = g[5]
            }
            else -> return null
        }
        if (negativo) return null
        val descUpper = desc.uppercase()
        if (IGNORAR.any { descUpper.contains(it) }) return null

        val valor = Dinheiro.lerCentavos(valorTxt.removePrefix("-")) ?: return null
        if (valor == 0L) return null

        val data = runCatching {
            val d = LocalDate.of(ano ?: vencimento.year, mes, dia)
            if (ano == null && d.isAfter(vencimento)) d.minusYears(1) else d
        }.getOrNull() ?: return null

        var descricao = desc.trim()
        var parcela: Int? = null
        var total: Int? = null
        PARCELA.find(descricao)?.let { p ->
            val a = p.groupValues[1].toInt()
            val b = p.groupValues[2].toInt()
            if (b in 2..24 && a in 1..b) {
                parcela = a; total = b
                descricao = descricao.substring(0, p.range.first).trim()
            }
        }
        return ItemFatura(data, valor, descricao, parcela, total)
    }
}
