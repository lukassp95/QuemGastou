package br.com.quemgastou.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.quemgastou.logica.Cartao
import br.com.quemgastou.logica.Ciclo
import br.com.quemgastou.logica.Dinheiro
import br.com.quemgastou.logica.Gasto
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaGastos(
    cartao: Cartao,
    pessoas: List<String>,
    gastos: List<Gasto>,
    onAdicionar: (Gasto) -> Unit,
    onExcluir: (String) -> Unit,
    onIrParaPessoas: () -> Unit,
) {
    if (pessoas.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Primeiro cadastre quem usa o cartão.")
            Button(onClick = onIrParaPessoas) { Text("Cadastrar pessoas") }
        }
        return
    }

    var novo by remember { mutableStateOf(false) }
    var ultimaPessoa by rememberSaveable { mutableStateOf(pessoas.first()) }
    var filtro by rememberSaveable { mutableStateOf<String?>(null) }
    var paraExcluir by remember { mutableStateOf<Gasto?>(null) }

    val doMes = gastos.filter { Ciclo.mesDoGasto(it, cartao) == Ciclo.mesDoGasto(Gasto("", "", 0, LocalDate.now()), cartao) }
    val visiveis = gastos.filter { filtro == null || it.pessoa == filtro }.sortedByDescending { it.data }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Na fatura atual", style = MaterialTheme.typography.titleMedium)
                        pessoas.forEach { p ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(p, Modifier.weight(1f))
                                Text(Dinheiro.formatar(doMes.filter { it.pessoa == p }.sumOf { it.valorCentavos }))
                            }
                        }
                    }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filtro == null, onClick = { filtro = null }, label = { Text("Todos") })
                    pessoas.forEach { p ->
                        FilterChip(selected = filtro == p, onClick = { filtro = p }, label = { Text(p) })
                    }
                }
            }
            if (visiveis.isEmpty()) item {
                Text("Nenhum gasto ainda. Toque em \"Lançar gasto\".", Modifier.padding(top = 16.dp))
            }
            visiveis.groupBy { Ciclo.mesDoGasto(it, cartao) }.toSortedMap(compareByDescending { it }).forEach { (m, doMesLista) ->
            item(key = "mes-$m") {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Text("Fatura de " + nomeMes(m), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(Dinheiro.formatar(doMesLista.sumOf { it.valorCentavos }), style = MaterialTheme.typography.titleMedium)
                }
            }
            items(doMesLista, key = { it.id }) { g ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.pessoa, style = MaterialTheme.typography.titleMedium)
                            Text(
                                g.data.format(FORMATO_DATA) +
                                    (if (g.descricao.isNotBlank()) " · ${g.descricao}" else "") +
                                    (if (g.parcelas > 1) " · ${g.parcelas}x" else "") +
                                    (if (g.parcelasPagas > 0) " · ${g.parcelasPagas} pagas" else "") +
                                    (if (g.automatico) " · criado pela fatura" else ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(Dinheiro.formatar(g.valorCentavos), style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { paraExcluir = g }) { Icon(Icons.Default.Delete, "Excluir") }
                    }
                }
            }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { novo = true },
            icon = { Icon(Icons.Default.Add, null) },
            text = { Text("Lançar gasto") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    if (novo) DialogoNovoGasto(
        cartao = cartao,
        pessoas = pessoas,
        pessoaInicial = filtro ?: ultimaPessoa.takeIf { it in pessoas } ?: pessoas.first(),
        onCancelar = { novo = false },
        onSalvar = { onAdicionar(it); ultimaPessoa = it.pessoa; novo = false },
    )

    paraExcluir?.let { g ->
        AlertDialog(
            onDismissRequest = { paraExcluir = null },
            title = { Text("Excluir gasto?") },
            text = { Text("${g.pessoa} · ${Dinheiro.formatar(g.valorCentavos)} · ${g.data.format(FORMATO_DATA)}") },
            confirmButton = { TextButton(onClick = { onExcluir(g.id); paraExcluir = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { paraExcluir = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DialogoNovoGasto(
    cartao: Cartao,
    pessoas: List<String>,
    pessoaInicial: String,
    onCancelar: () -> Unit,
    onSalvar: (Gasto) -> Unit,
) {
    var pessoa by remember { mutableStateOf(pessoaInicial) }
    var valor by remember { mutableStateOf("") }
    var descricao by remember { mutableStateOf("") }
    var data by remember { mutableStateOf(LocalDate.now()) }
    var parcelas by remember { mutableIntStateOf(1) }
    var pagas by remember { mutableIntStateOf(0) }
    var digitouParcela by remember { mutableStateOf(false) }
    val digitado = Dinheiro.lerCentavos(valor)
    val total = if (digitado == null) null else if (digitouParcela && parcelas > 1) digitado * parcelas else digitado
    val valorParcela = if (total == null) null else total / parcelas
    val mesCalculado = Ciclo.mesDoGasto(Gasto("", "", 0, data), cartao)
    var mesEscolhido by remember { mutableStateOf<YearMonth?>(null) }
    val mesFatura = mesEscolhido ?: mesCalculado

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Novo gasto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Quem gastou?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pessoas.forEach { p ->
                        FilterChip(selected = pessoa == p, onClick = { pessoa = p }, label = { Text(p) })
                    }
                }
                Contador("Parcelas", if (parcelas == 1) "à vista" else "${parcelas}x",
                    onMenos = { if (parcelas > 1) { parcelas--; if (pagas > parcelas - 1) pagas = parcelas - 1 } },
                    onMais = { if (parcelas < 24) parcelas++ })
                if (parcelas > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !digitouParcela, onClick = { digitouParcela = false }, label = { Text("Digitar valor total") })
                        FilterChip(selected = digitouParcela, onClick = { digitouParcela = true }, label = { Text("Digitar valor da parcela") })
                    }
                }
                OutlinedTextField(
                    value = valor, onValueChange = { valor = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text(if (digitouParcela && parcelas > 1) "Valor da parcela (R$)" else "Valor total (R$)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = valor.isNotEmpty() && digitado == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                CampoData("Data da compra", data) { data = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vai para a fatura de", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { mesEscolhido = mesFatura.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior")
                    }
                    Text(nomeMes(mesFatura).substringBefore(" de "), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { mesEscolhido = mesFatura.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês")
                    }
                }
                val dica = when {
                    mesEscolhido != null && mesEscolhido != mesCalculado -> "Escolhido na mão."
                    cartao.diaFechamento == null -> "Dica: coloque o melhor dia de compra na aba Cartão e o app calcula sozinho."
                    mesCalculado != YearMonth.from(data) && data.dayOfMonth >= (cartao.diaFechamento ?: 32) ->
                        "Comprou no melhor dia de compra (dia ${cartao.diaFechamento}) ou depois: vai para a próxima fatura."
                    else -> null
                }
                dica?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OutlinedTextField(
                    value = descricao, onValueChange = { descricao = it.take(40) },
                    label = { Text("Onde? (opcional)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parcelas > 1) {
                    Contador("Parcelas já pagas", "$pagas de $parcelas",
                        onMenos = { if (pagas > 0) pagas-- },
                        onMais = { if (pagas < parcelas - 1) pagas++ })
                    if (total != null && valorParcela != null) {
                        val faltam = parcelas - pagas
                        Text(
                            "${parcelas}x de ${Dinheiro.formatar(valorParcela)} · total ${Dinheiro.formatar(total)}\n" +
                                (if (pagas > 0) "Já pago: ${pagas * 100 / parcelas}% (${Dinheiro.formatar(valorParcela * pagas)})\n" else "") +
                                "Falta: ${faltam}x = ${Dinheiro.formatar(valorParcela * faltam)} · próxima é a ${pagas + 1}/$parcelas",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = total != null && total > 0,
                onClick = { onSalvar(Gasto("", pessoa, total!!, data, parcelas, descricao.trim(), pagas,
                    mesFatura = mesEscolhido?.takeIf { it != mesCalculado })) },
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun Contador(rotulo: String, valor: String, onMenos: () -> Unit, onMais: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(rotulo, Modifier.weight(1f))
        OutlinedIconButton(onClick = onMenos) { Text("−") }
        Text(valor, Modifier.padding(horizontal = 12.dp))
        OutlinedIconButton(onClick = onMais) { Text("+") }
    }
}
