package br.com.quemgastou.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.quemgastou.logica.Cartao
import br.com.quemgastou.logica.Gasto

/** Configuração do cartão selecionado: nome, dias do ciclo e pessoas que usam. */
@Composable
fun TelaCartao(
    cartao: Cartao,
    podeExcluir: Boolean,
    gastos: List<Gasto>,
    onSalvar: (nome: String, diaFechamento: Int?, diaVencimento: Int?) -> Unit,
    onExcluirCartao: () -> Unit,
    onAdicionarPessoa: (String) -> Unit,
    onRemoverPessoa: (String) -> Unit,
) {
    // remember(cartao.id): ao trocar de cartão, os campos recarregam.
    var nomeCartao by remember(cartao.id, cartao.nome) { mutableStateOf(cartao.nome) }
    var fech by remember(cartao.id, cartao.diaFechamento) { mutableStateOf(cartao.diaFechamento?.toString() ?: "") }
    var venc by remember(cartao.id, cartao.diaVencimento) { mutableStateOf(cartao.diaVencimento?.toString() ?: "") }
    var nome by remember { mutableStateOf("") }
    var paraRemover by remember { mutableStateOf<String?>(null) }
    var confirmarExclusao by remember { mutableStateOf(false) }

    fun dia(t: String) = t.toIntOrNull()?.takeIf { it in 1..31 }
    val mudou = nomeCartao.trim() != cartao.nome || dia(fech) != cartao.diaFechamento || dia(venc) != cartao.diaVencimento
    fun adicionar() {
        if (nome.isNotBlank()) { onAdicionarPessoa(nome.trim()); nome = "" }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dados do cartão", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = nomeCartao, onValueChange = { nomeCartao = it.take(25) },
                        label = { Text("Nome do cartão") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fech, onValueChange = { fech = it.filter(Char::isDigit).take(2) },
                            label = { Text("Melhor dia de compra") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = fech.isNotEmpty() && dia(fech) == null,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = venc, onValueChange = { venc = it.filter(Char::isDigit).take(2) },
                            label = { Text("Dia do vencimento") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = venc.isNotEmpty() && dia(venc) == null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        "Compras feitas a partir do melhor dia de compra vão para a fatura do mês seguinte. " +
                            "Se você importar um PDF que traga essas datas, o app preenche sozinho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onSalvar(nomeCartao.trim().ifEmpty { cartao.nome }, dia(fech), dia(venc)) },
                        enabled = mudou,
                    ) { Text("Salvar") }
                }
            }
        }

        item {
            Text("Quem usa este cartão?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(
                    value = nome, onValueChange = { nome = it.take(30) },
                    label = { Text("Nome") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { adicionar() }),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { adicionar() }, enabled = nome.isNotBlank(), modifier = Modifier.padding(start = 8.dp)) {
                    Text("Adicionar")
                }
            }
        }
        items(cartao.pessoas, key = { it }) { p ->
            val qtd = gastos.count { it.pessoa == p }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p, style = MaterialTheme.typography.titleMedium)
                        Text("$qtd gasto(s) lançado(s)", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { paraRemover = p }) { Icon(Icons.Default.Delete, "Remover") }
                }
            }
        }

        if (podeExcluir) item {
            OutlinedButton(onClick = { confirmarExclusao = true }, modifier = Modifier.padding(top = 24.dp)) {
                Text("Excluir este cartão", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    paraRemover?.let { p ->
        AlertDialog(
            onDismissRequest = { paraRemover = null },
            title = { Text("Remover $p?") },
            text = { Text("Os gastos já lançados dela continuam salvos.") },
            confirmButton = { TextButton(onClick = { onRemoverPessoa(p); paraRemover = null }) { Text("Remover") } },
            dismissButton = { TextButton(onClick = { paraRemover = null }) { Text("Cancelar") } },
        )
    }
    if (confirmarExclusao) AlertDialog(
        onDismissRequest = { confirmarExclusao = false },
        title = { Text("Excluir ${cartao.nome}?") },
        text = { Text("Apaga o cartão, as pessoas, os gastos e as faturas dele. Não dá para desfazer.") },
        confirmButton = { TextButton(onClick = { confirmarExclusao = false; onExcluirCartao() }) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") } },
    )
}
