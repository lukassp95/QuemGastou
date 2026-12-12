package br.com.quemgastou.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.quemgastou.dados.Fatura
import br.com.quemgastou.logica.Cartao
import br.com.quemgastou.logica.Ciclo
import br.com.quemgastou.logica.Dinheiro
import br.com.quemgastou.logica.Gasto
import br.com.quemgastou.logica.Projecao
import br.com.quemgastou.logica.Resultado
import java.time.YearMonth

@Composable
fun TelaPainel(
    cartao: Cartao,
    pessoas: List<String>,
    gastos: List<Gasto>,
    faturas: List<Fatura>,
    onNovoGasto: (Gasto) -> Unit,
    onAbrirFatura: (String) -> Unit,
    onIrParaPessoas: () -> Unit,
) {
    if (pessoas.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Bem-vindo ao Quem Gastou?", style = MaterialTheme.typography.headlineSmall)
            Text("Primeiro cadastre quem usa o cartão.")
            Button(onClick = onIrParaPessoas) { Text("Cadastrar pessoas") }
        }
        return
    }

    var novo by remember { mutableStateOf(false) }
    val ultimoMesComFatura = faturas.maxOfOrNull { YearMonth.from(it.vencimento) }
    var mes by rememberSaveable {
        mutableStateOf(listOfNotNull(YearMonth.now(), ultimoMesComFatura).max())
    }
    val fatura = faturas.firstOrNull { YearMonth.from(it.vencimento) == mes }
    // Fatura usada para prever: a do mês, ou a última antes dele.
    val base = fatura ?: faturas.filter { YearMonth.from(it.vencimento) < mes }.maxByOrNull { it.vencimento }
    val previsao = base?.let { Projecao.meses(it.itens, it.vencimento) } ?: emptyList()
    val previsaoDoMes = if (fatura == null) previsao.firstOrNull { it.mes == mes } else null
    val lancadosNoMes = gastos.filter { Ciclo.mesDoGasto(it, cartao) == mes }

    val titulo: String
    val totais: Map<String, Long>
    val semDonoValor: Long
    val semDonoQtd: Int
    if (fatura != null) {
        titulo = "Fatura · vence ${fatura.vencimento.format(FORMATO_DATA)}"
        totais = Resultado.totais(fatura.itens)
        val semDono = fatura.itens.filter { it.dono == null }
        semDonoValor = semDono.sumOf { it.valorCentavos }
        semDonoQtd = semDono.size
    } else if (previsaoDoMes != null) {
        titulo = "Previsão: parcelas que já vieram na fatura de ${nomeMes(YearMonth.from(base!!.vencimento))}"
        totais = previsaoDoMes.porPessoa
        semDonoValor = previsaoDoMes.semDono
        semDonoQtd = 0
    } else {
        titulo = "Gastos lançados para esta fatura (ainda não importada)"
        totais = lancadosNoMes
            .groupBy { it.pessoa }.mapValues { (_, l) -> l.sumOf { it.valorCentavos } }
        semDonoValor = 0L
        semDonoQtd = 0
    }
    val total = totais.values.sum() + semDonoValor
    val todas = (pessoas + totais.keys).distinct()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { mes = mes.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior")
            }
            Text(nomeMes(mes), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { mes = mes.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês")
            }
        }
        Text(titulo, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Dinheiro.formatar(total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Medium)

        // Barra com a fatia de cada pessoa
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
            if (total == 0L) {
                Box(Modifier.fillMaxSize().background(COR_SEM_DONO.fundo))
            } else {
                todas.forEach { p ->
                    val v = totais[p] ?: 0L
                    if (v > 0) Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(corDaPessoa(pessoas, p).forte))
                }
                if (semDonoValor > 0) Box(Modifier.weight(semDonoValor.toFloat()).fillMaxHeight().background(COR_SEM_DONO.forte))
            }
        }

        // Cartões por pessoa, 2 por linha
        todas.chunked(2).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linha.forEach { p -> CartaoPessoa(p, totais[p] ?: 0L, total, corDaPessoa(pessoas, p), Modifier.weight(1f)) }
                if (linha.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (fatura != null && semDonoQtd > 0) {
            Card(
                onClick = { onAbrirFatura(fatura.id) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFAEEDA), contentColor = Color(0xFF633806)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, Modifier.size(20.dp))
                    Text(
                        "$semDonoQtd gasto(s) sem dono · ${Dinheiro.formatar(semDonoValor)}",
                        Modifier.weight(1f).padding(start = 8.dp),
                    )
                    Text("Escolher", fontWeight = FontWeight.Medium)
                }
            }
        }
        if (previsaoDoMes != null) {
            Text(
                "Ainda faltam as compras novas. Lançado no app para esta fatura: " +
                    Dinheiro.formatar(lancadosNoMes.sumOf { it.valorCentavos }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (fatura == null) {
            Text(
                "Quando importar a fatura na aba Faturas, aqui aparece quanto cada um deve.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = { novo = true },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
        ) {
            Icon(Icons.Default.Add, null)
            Text("Lançar gasto", Modifier.padding(start = 8.dp))
        }

        if (fatura != null && previsao.isNotEmpty()) {
            ParcelasFuturas(pessoas, fatura, previsao, onVerMes = { mes = it })
        }
    }

    if (novo) DialogoNovoGasto(
        cartao = cartao,
        pessoas = pessoas,
        pessoaInicial = pessoas.first(),
        onCancelar = { novo = false },
        onSalvar = { onNovoGasto(it); novo = false },
    )
}

@Composable
private fun CartaoPessoa(nome: String, valor: Long, total: Long, cor: CorPessoa, modifier: Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = cor.fundo, contentColor = cor.texto),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(nome, style = MaterialTheme.typography.bodyMedium)
            Text(Dinheiro.formatar(valor), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            if (total > 0) Text("${valor * 100 / total}% do total", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ParcelasFuturas(
    pessoas: List<String>,
    fatura: Fatura,
    previsao: List<Projecao.Mes>,
    onVerMes: (YearMonth) -> Unit,
) {
    val restante = Projecao.restante(fatura.itens, fatura.vencimento)
    Text("Parcelas que ainda vão vir", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
    Text(
        "Calculado pelas parcelas desta fatura. Compras novas entram quando forem lançadas.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    // Quanto cada pessoa ainda deve no total
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (pessoas + restante.keys.filterNotNull()).distinct().forEach { p ->
                val r = restante[p] ?: return@forEach
                val cor = corDaPessoa(pessoas, p)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(cor.forte))
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(p)
                        Text(
                            "${r.parcelas} parcela(s) · termina em ${nomeMes(r.ultimoMes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(Dinheiro.formatar(r.valor), fontWeight = FontWeight.Medium)
                }
            }
            restante[null]?.let { r ->
                Row {
                    Text("Sem dono", Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                    Text(Dinheiro.formatar(r.valor), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // Mês a mês
    previsao.forEach { m ->
        Card(onClick = { onVerMes(m.mes) }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(nomeMes(m.mes), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(Dinheiro.formatar(m.total), fontWeight = FontWeight.Medium)
                }
                Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                    m.porPessoa.forEach { (p, v) ->
                        Box(Modifier.weight(v.toFloat()).fillMaxHeight().background(corDaPessoa(pessoas, p).forte))
                    }
                    if (m.semDono > 0) Box(Modifier.weight(m.semDono.toFloat()).fillMaxHeight().background(COR_SEM_DONO.forte))
                }
                Text(
                    m.porPessoa.entries.joinToString(" · ") { "${it.key} ${Dinheiro.formatar(it.value)}" } +
                        (if (m.semDono > 0) " · sem dono ${Dinheiro.formatar(m.semDono)}" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
