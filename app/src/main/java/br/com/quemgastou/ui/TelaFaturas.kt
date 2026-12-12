package br.com.quemgastou.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import br.com.quemgastou.dados.Fatura
import br.com.quemgastou.dados.PdfTexto
import br.com.quemgastou.logica.Cartao
import br.com.quemgastou.logica.Ciclo
import br.com.quemgastou.logica.Conciliador
import br.com.quemgastou.logica.Dinheiro
import br.com.quemgastou.logica.Gasto
import br.com.quemgastou.logica.ItemFatura
import br.com.quemgastou.logica.LeitorFatura
import br.com.quemgastou.logica.Resultado
import br.com.quemgastou.logica.Status
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TelaFaturas(
    cartao: Cartao,
    pessoas: List<String>,
    gastos: List<Gasto>,
    faturas: List<Fatura>,
    onSalvarFatura: (LocalDate, Resultado, Int?) -> String,
    onDono: (String, Int, String) -> Unit,
    onExcluir: (String) -> Unit,
    abertaId: String?,
    onAbrir: (String?) -> Unit,
) {
    var pdf by remember { mutableStateOf<Uri?>(null) }
    val seletor = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pdf = uri
    }

    val aberta = faturas.firstOrNull { it.id == abertaId }
    if (aberta != null) {
        BackHandler { onAbrir(null) }
        DetalheFatura(
            fatura = aberta, cartao = cartao, pessoas = pessoas, gastos = gastos,
            onVoltar = { onAbrir(null) },
            onDono = { i, dono -> onDono(aberta.id, i, dono) },
            onExcluir = { onExcluir(aberta.id); onAbrir(null) },
        )
        return
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Button(onClick = { seletor.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
                Text("Importar fatura (PDF)")
            }
        }
        if (faturas.isEmpty()) item { Text("Nenhuma fatura ainda.", Modifier.padding(top = 16.dp)) }
        items(faturas, key = { it.id }) { f ->
            val pendentes = f.itens.count { it.dono == null }
            Card(Modifier.fillMaxWidth().clickable { onAbrir(f.id) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(nomeMes(java.time.YearMonth.from(f.vencimento)), style = MaterialTheme.typography.titleMedium)
                    Text("Vence ${f.vencimento.format(FORMATO_DATA)}", style = MaterialTheme.typography.bodySmall)
                    Text("Total: ${Dinheiro.formatar(f.itens.sumOf { it.valorCentavos })} · ${f.itens.size} lançamentos")
                    if (pendentes > 0) Text(
                        "$pendentes lançamento(s) sem dono definido",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    pdf?.let { uri ->
        DialogoImportar(
            uri = uri, cartao = cartao, gastos = gastos, onSalvarFatura = onSalvarFatura,
            onFechar = { id -> pdf = null; if (id != null) onAbrir(id) },
        )
    }
}

@Composable
private fun DialogoImportar(
    uri: Uri,
    cartao: Cartao,
    gastos: List<Gasto>,
    onSalvarFatura: (LocalDate, Resultado, Int?) -> String,
    onFechar: (String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var vencimento by remember { mutableStateOf(LocalDate.now()) }
    var lidoDoPdf by remember { mutableStateOf(false) }
    var diaFechamentoLido by remember { mutableStateOf<Int?>(null) }
    var senha by remember { mutableStateOf("") }
    var processando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    // Tenta ler as datas do cabeçalho logo que o PDF é escolhido (se não tiver senha).
    LaunchedEffect(uri) {
        val info = withContext(Dispatchers.IO) {
            runCatching { LeitorFatura.info(PdfTexto.extrair(context, uri, "")) }.getOrNull()
        }
        info?.vencimento?.let { vencimento = it; lidoDoPdf = true }
        diaFechamentoLido = info?.diaFechamento
    }

    AlertDialog(
        onDismissRequest = { if (!processando) onFechar(null) },
        title = { Text("Importar fatura · ${cartao.nome}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (lidoDoPdf) "Vencimento lido do PDF. Confira:" else "Informe o vencimento desta fatura:",
                    style = MaterialTheme.typography.bodySmall,
                )
                CampoData("Vencimento", vencimento) { vencimento = it; lidoDoPdf = false }
                diaFechamentoLido?.let {
                    Text("Melhor dia de compra encontrado no PDF: dia $it", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = senha, onValueChange = { senha = it },
                    label = { Text("Senha do PDF (se tiver)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (processando) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
        },
        confirmButton = {
            TextButton(enabled = !processando, onClick = {
                scope.launch {
                    processando = true; erro = null
                    val r = withContext(Dispatchers.IO) {
                        runCatching {
                            val texto = PdfTexto.extrair(context, uri, senha)
                            LeitorFatura.info(texto) to texto
                        }
                    }
                    processando = false
                    r.onSuccess { (info, texto) ->
                        // Com senha, só agora dá para ler o cabeçalho.
                        if (!lidoDoPdf && info.vencimento != null && senha.isNotEmpty()) vencimento = info.vencimento
                        val diaFech = diaFechamentoLido ?: info.diaFechamento
                        val itens = LeitorFatura.ler(texto, vencimento)
                        if (itens.isEmpty()) {
                            erro = "Não encontrei lançamentos neste PDF. O layout desse banco pode ser diferente."
                        } else {
                            // Só entram gastos que caem nesta fatura (ou antes). Os de depois do
                            // fechamento ficam para a próxima. Parcelados entram sempre.
                            val mes = YearMonth.from(vencimento)
                            val candidatos = gastos.filter { it.parcelas > 1 || Ciclo.mesDoGasto(it, cartao) <= mes }
                            val resultado = Conciliador.conciliar(itens, candidatos)
                            onFechar(onSalvarFatura(vencimento, resultado, diaFech))
                        }
                    }.onFailure { e ->
                        erro = if (e is InvalidPasswordException) "Esse PDF tem senha. Digite a senha acima."
                        else "Não consegui ler o PDF."
                    }
                }
            }) { Text("Processar") }
        },
        dismissButton = { TextButton(enabled = !processando, onClick = { onFechar(null) }) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetalheFatura(
    fatura: Fatura,
    cartao: Cartao,
    pessoas: List<String>,
    gastos: List<Gasto>,
    onVoltar: () -> Unit,
    onDono: (Int, String) -> Unit,
    onExcluir: () -> Unit,
) {
    val totais = Resultado.totais(fatura.itens)
    val semDono = fatura.itens.filter { it.dono == null }.sumOf { it.valorCentavos }
    val todas = (pessoas + totais.keys).distinct()
    val indexados = fatura.itens.withIndex().toList()
    val pendentes = indexados.filter { it.value.dono == null }
    val definidos = indexados.filter { it.value.dono != null }
    val naoAchados = gastos.filter { it.id in fatura.naoEncontrados }
    val mesDaFatura = YearMonth.from(fatura.vencimento)
    val proximaFatura = gastos.filter { it.parcelas == 1 && Ciclo.mesDoGasto(it, cartao) == mesDaFatura.plusMonths(1) }
    var confirmarExclusao by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                Text("Fatura de ${nomeMes(java.time.YearMonth.from(fatura.vencimento))}", style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Quanto cada um deve", style = MaterialTheme.typography.titleMedium)
                    todas.forEach { p -> LinhaValor(p, totais[p] ?: 0L) }
                    if (semDono > 0) LinhaValor("Sem dono ainda", semDono, cor = MaterialTheme.colorScheme.error)
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    LinhaValor("Total da fatura", fatura.itens.sumOf { it.valorCentavos }, negrito = true)
                }
            }
        }

        if (pendentes.isNotEmpty()) {
            item { Titulo("Escolher o dono (${pendentes.size})") }
            items(pendentes, key = { "p${it.index}" }) { (i, item) ->
                CartaoItem(item, todas, sempreAberto = true) { onDono(i, it) }
            }
        }

        item { Titulo("Identificados (${definidos.size})") }
        items(definidos, key = { "d${it.index}" }) { (i, item) ->
            CartaoItem(item, todas, sempreAberto = false) { onDono(i, it) }
        }

        if (naoAchados.isNotEmpty()) {
            item { Titulo("Lançados mas não achados na fatura") }
            item {
                Text(
                    "Podem cair na próxima fatura, ou o valor/data foi digitado diferente.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            items(naoAchados, key = { "n${it.id}" }) { g ->
                Text("${g.pessoa} · ${g.data.format(FORMATO_DIA)} · ${g.descricao.ifBlank { "Gasto" }} · ${Dinheiro.formatar(g.valorCentavos)}")
            }
        }

        if (proximaFatura.isNotEmpty()) {
            item { Titulo("Vão para a fatura de ${nomeMes(mesDaFatura.plusMonths(1))}") }
            item {
                Text(
                    "Lançados depois do melhor dia de compra (ou marcados na mão para o mês seguinte).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            items(proximaFatura, key = { "prox${it.id}" }) { g ->
                Text("${g.pessoa} · ${g.data.format(FORMATO_DIA)} · ${g.descricao.ifBlank { "Gasto" }} · ${Dinheiro.formatar(g.valorCentavos)}")
            }
        }

        item {
            TextButton(onClick = { confirmarExclusao = true }, modifier = Modifier.padding(top = 16.dp)) {
                Text("Excluir esta fatura", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmarExclusao) AlertDialog(
        onDismissRequest = { confirmarExclusao = false },
        title = { Text("Excluir fatura?") },
        text = { Text("Os gastos lançados não são apagados. Você pode importar a fatura de novo.") },
        confirmButton = { TextButton(onClick = { confirmarExclusao = false; onExcluir() }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun LinhaValor(rotulo: String, centavos: Long, negrito: Boolean = false, cor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) {
    val peso = if (negrito) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(rotulo, Modifier.weight(1f), fontWeight = peso, color = cor)
        Text(Dinheiro.formatar(centavos), fontWeight = peso, color = cor)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartaoItem(
    item: ItemFatura,
    pessoas: List<String>,
    sempreAberto: Boolean,
    onEscolher: (String) -> Unit,
) {
    var aberto by remember { mutableStateOf(false) }
    val mostrarOpcoes = sempreAberto || aberto
    val cores = if (item.dono == null) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    else CardDefaults.cardColors()

    Card(
        colors = cores,
        modifier = Modifier.fillMaxWidth().clickable(enabled = !sempreAberto) { aberto = !aberto },
    ) {
        Column(Modifier.padding(12.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(item.descricao.ifBlank { "Lançamento" }, style = MaterialTheme.typography.titleSmall)
                    val parcela = if (item.parcela != null) " · parcela ${item.parcela}/${item.totalParcelas}" else ""
                    Text(item.data.format(FORMATO_DIA) + parcela, style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Dinheiro.formatar(item.valorCentavos), style = MaterialTheme.typography.titleSmall)
                    item.dono?.let {
                        Text(it + if (item.status == Status.MANUAL) " (manual)" else "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            when (item.status) {
                Status.AMBIGUO -> Text(
                    "Mais de uma pessoa lançou esse valor nessa data: ${item.candidatos.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Status.SEM_DONO -> Text("Ninguém lançou esse gasto.", style = MaterialTheme.typography.bodySmall)
                else -> {}
            }
            if (mostrarOpcoes && item.parcela != null && item.totalParcelas != null && item.parcela < item.totalParcelas) {
                Text(
                    "Parcela ${item.parcela}/${item.totalParcelas}: as próximas já vão ficar com quem você escolher.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (mostrarOpcoes) {
                val ordem = (item.candidatos + pessoas).distinct()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    ordem.forEach { p ->
                        SuggestionChip(
                            onClick = { onEscolher(p); aberto = false },
                            label = { Text(if (p in item.candidatos) "$p ★" else p) },
                        )
                    }
                }
            }
        }
    }
}
