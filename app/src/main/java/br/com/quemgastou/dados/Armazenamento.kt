package br.com.quemgastou.dados

import android.content.Context
import br.com.quemgastou.logica.Cartao
import br.com.quemgastou.logica.Gasto
import br.com.quemgastou.logica.ItemFatura
import br.com.quemgastou.logica.Parcelamento
import br.com.quemgastou.logica.Resultado
import br.com.quemgastou.logica.Status
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class Fatura(
    val id: String,
    val vencimento: LocalDate,
    val itens: List<ItemFatura>,
    val naoEncontrados: List<String>,
    val cartaoId: String = "",
)

private const val CARTAO_PADRAO = "cartao-1"

data class Estado(
    val cartoes: List<Cartao> = listOf(Cartao(CARTAO_PADRAO, "Cartão 1")),
    val cartaoAtualId: String = CARTAO_PADRAO,
    val gastos: List<Gasto> = emptyList(),
    val faturas: List<Fatura> = emptyList(),
) {
    /** Cartão selecionado no topo do app. */
    val cartao: Cartao get() = cartoes.firstOrNull { it.id == cartaoAtualId } ?: cartoes.first()
    val gastosDoCartao: List<Gasto> get() = gastos.filter { it.cartaoId == cartao.id }
    val faturasDoCartao: List<Fatura> get() = faturas.filter { it.cartaoId == cartao.id }
}

/** Guarda tudo num arquivo JSON dentro do celular. */
class Armazenamento(context: Context) {
    private val arquivo = File(context.filesDir, "dados.json")
    private val _estado = MutableStateFlow(carregar())
    val estado: StateFlow<Estado> = _estado

    // ---------- Cartões ----------

    fun criarCartao(nome: String) = atualizar { e ->
        val c = Cartao(UUID.randomUUID().toString(), nome)
        e.copy(cartoes = e.cartoes + c, cartaoAtualId = c.id)
    }

    fun selecionarCartao(id: String) = atualizar { it.copy(cartaoAtualId = id) }

    fun editarCartao(nome: String, diaFechamento: Int?, diaVencimento: Int?) = mudarCartao {
        it.copy(nome = nome, diaFechamento = diaFechamento, diaVencimento = diaVencimento)
    }

    /** Apaga o cartão atual com os gastos e faturas dele. Sempre sobra pelo menos um cartão. */
    fun excluirCartaoAtual() = atualizar { e ->
        if (e.cartoes.size <= 1) return@atualizar e
        val id = e.cartao.id
        val resto = e.cartoes.filterNot { it.id == id }
        e.copy(
            cartoes = resto,
            cartaoAtualId = resto.first().id,
            gastos = e.gastos.filterNot { it.cartaoId == id },
            faturas = e.faturas.filterNot { it.cartaoId == id },
        )
    }

    fun adicionarPessoa(nome: String) = mudarCartao { c ->
        if (c.pessoas.any { it.equals(nome, ignoreCase = true) }) c else c.copy(pessoas = c.pessoas + nome)
    }

    fun removerPessoa(nome: String) = mudarCartao { it.copy(pessoas = it.pessoas - nome) }

    private fun mudarCartao(f: (Cartao) -> Cartao) = atualizar { e ->
        e.copy(cartoes = e.cartoes.map { if (it.id == e.cartao.id) f(it) else it })
    }

    // ---------- Gastos ----------

    fun adicionarGasto(g: Gasto) = atualizar { e ->
        e.copy(gastos = e.gastos + g.copy(id = UUID.randomUUID().toString(), cartaoId = e.cartao.id))
    }

    fun excluirGasto(id: String) = atualizar { e -> e.copy(gastos = e.gastos.filterNot { it.id == id }) }

    // ---------- Faturas ----------

    /**
     * Salva a fatura no cartão atual. Uma por mês: importar de novo substitui a anterior.
     * Se o PDF trouxe o dia de fechamento e o cartão ainda não tinha, guarda no cartão.
     */
    fun salvarFatura(vencimento: LocalDate, r: Resultado, diaFechamentoLido: Int?): String {
        val e0 = _estado.value
        val cartaoId = e0.cartao.id
        val f = Fatura(UUID.randomUUID().toString(), vencimento, r.itens, r.gastosNaoEncontrados.map { it.id }, cartaoId)
        val mes = YearMonth.from(vencimento)
        atualizar { e ->
            e.copy(
                faturas = (e.faturas.filterNot { it.cartaoId == cartaoId && YearMonth.from(it.vencimento) == mes } + f)
                    .sortedByDescending { it.vencimento },
                cartoes = e.cartoes.map { c ->
                    if (c.id != cartaoId) c
                    else c.copy(
                        diaFechamento = c.diaFechamento ?: diaFechamentoLido,
                        diaVencimento = c.diaVencimento ?: vencimento.dayOfMonth,
                    )
                },
            )
        }
        return f.id
    }

    fun definirDono(faturaId: String, indice: Int, dono: String) = atualizar { e ->
        val fatura = e.faturas.first { it.id == faturaId }
        val m = Parcelamento.definirDono(fatura.itens, indice, dono, e.gastos, { UUID.randomUUID().toString() }, fatura.cartaoId)
        e.copy(
            gastos = m.gastos,
            faturas = e.faturas.map { if (it.id == faturaId) it.copy(itens = m.itens) else it },
        )
    }

    fun excluirFatura(id: String) = atualizar { e -> e.copy(faturas = e.faturas.filterNot { it.id == id }) }

    // ---------- Arquivo ----------

    private fun atualizar(f: (Estado) -> Estado) {
        val novo = f(_estado.value)
        _estado.value = novo
        val tmp = File(arquivo.parentFile, "dados.tmp")
        tmp.writeText(paraJson(novo).toString())
        tmp.renameTo(arquivo)
    }

    private fun carregar(): Estado {
        if (!arquivo.exists()) return Estado()
        return runCatching { deJson(JSONObject(arquivo.readText())) }.getOrElse {
            // Não perde nada: guarda o arquivo com problema e começa vazio.
            arquivo.copyTo(File(arquivo.parentFile, "dados-com-erro.json"), overwrite = true)
            Estado()
        }
    }

    private companion object {
        fun nulo(v: Any?): Any = v ?: JSONObject.NULL

        fun paraJson(e: Estado) = JSONObject()
            .put("versao", 2)
            .put("cartaoAtualId", e.cartaoAtualId)
            .put("cartoes", JSONArray(e.cartoes.map { c ->
                JSONObject().put("id", c.id).put("nome", c.nome).put("pessoas", JSONArray(c.pessoas))
                    .put("diaFechamento", nulo(c.diaFechamento)).put("diaVencimento", nulo(c.diaVencimento))
            }))
            .put("gastos", JSONArray(e.gastos.map { g ->
                JSONObject().put("id", g.id).put("pessoa", g.pessoa).put("valor", g.valorCentavos)
                    .put("data", g.data.toString()).put("parcelas", g.parcelas).put("descricao", g.descricao)
                    .put("parcelasPagas", g.parcelasPagas).put("automatico", g.automatico)
                    .put("cartaoId", g.cartaoId).put("mesFatura", nulo(g.mesFatura?.toString()))
            }))
            .put("faturas", JSONArray(e.faturas.map { f ->
                JSONObject().put("id", f.id).put("vencimento", f.vencimento.toString())
                    .put("cartaoId", f.cartaoId)
                    .put("naoEncontrados", JSONArray(f.naoEncontrados))
                    .put("itens", JSONArray(f.itens.map { i ->
                        JSONObject().put("data", i.data.toString()).put("valor", i.valorCentavos)
                            .put("descricao", i.descricao)
                            .put("parcela", nulo(i.parcela))
                            .put("totalParcelas", nulo(i.totalParcelas))
                            .put("dono", nulo(i.dono))
                            .put("gastoId", nulo(i.gastoId))
                            .put("status", i.status.name)
                            .put("candidatos", JSONArray(i.candidatos))
                    }))
            }))

        fun deJson(o: JSONObject): Estado {
            // Versão antiga (um cartão só): as pessoas viram o "Cartão 1".
            val cartoes = objetos(o.optJSONArray("cartoes")).map { c ->
                Cartao(
                    id = c.getString("id"),
                    nome = c.optString("nome", "Cartão"),
                    pessoas = strings(c.optJSONArray("pessoas")),
                    diaFechamento = if (c.isNull("diaFechamento")) null else c.getInt("diaFechamento"),
                    diaVencimento = if (c.isNull("diaVencimento")) null else c.getInt("diaVencimento"),
                )
            }.ifEmpty { listOf(Cartao(CARTAO_PADRAO, "Cartão 1", strings(o.optJSONArray("pessoas")))) }
            val primeiro = cartoes.first().id
            fun cartaoDe(x: JSONObject) = x.optString("cartaoId", "").ifEmpty { primeiro }

            return Estado(
                cartoes = cartoes,
                cartaoAtualId = o.optString("cartaoAtualId", primeiro).takeIf { id -> cartoes.any { it.id == id } } ?: primeiro,
                gastos = objetos(o.optJSONArray("gastos")).map { g ->
                    Gasto(
                        id = g.getString("id"), pessoa = g.getString("pessoa"), valorCentavos = g.getLong("valor"),
                        data = LocalDate.parse(g.getString("data")), parcelas = g.optInt("parcelas", 1),
                        descricao = g.optString("descricao", ""),
                        parcelasPagas = g.optInt("parcelasPagas", 0),
                        automatico = g.optBoolean("automatico", false),
                        cartaoId = cartaoDe(g),
                        mesFatura = if (g.isNull("mesFatura")) null else YearMonth.parse(g.getString("mesFatura")),
                    )
                },
                faturas = objetos(o.optJSONArray("faturas")).map { f ->
                    Fatura(
                        id = f.getString("id"),
                        vencimento = LocalDate.parse(f.getString("vencimento")),
                        naoEncontrados = strings(f.optJSONArray("naoEncontrados")),
                        cartaoId = cartaoDe(f),
                        itens = objetos(f.optJSONArray("itens")).map { i ->
                            ItemFatura(
                                data = LocalDate.parse(i.getString("data")),
                                valorCentavos = i.getLong("valor"),
                                descricao = i.optString("descricao", ""),
                                parcela = if (i.isNull("parcela")) null else i.getInt("parcela"),
                                totalParcelas = if (i.isNull("totalParcelas")) null else i.getInt("totalParcelas"),
                                dono = if (i.isNull("dono")) null else i.getString("dono"),
                                gastoId = if (i.isNull("gastoId")) null else i.getString("gastoId"),
                                status = runCatching { Status.valueOf(i.getString("status")) }.getOrDefault(Status.SEM_DONO),
                                candidatos = strings(i.optJSONArray("candidatos")),
                            )
                        },
                    )
                },
            )
        }

        fun strings(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
        fun objetos(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) }
    }
}
