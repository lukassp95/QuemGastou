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
import androidx.compose.ui.unit.dp
import br.com.quemgastou.logica.Gasto

@Composable
fun TelaPessoas(
    pessoas: List<String>,
    gastos: List<Gasto>,
    onAdicionar: (String) -> Unit,
    onRemover: (String) -> Unit,
) {
    var nome by remember { mutableStateOf("") }
    var paraRemover by remember { mutableStateOf<String?>(null) }
    fun adicionar() {
        if (nome.isNotBlank()) { onAdicionar(nome.trim()); nome = "" }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Quem usa o cartão?", style = MaterialTheme.typography.titleMedium)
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
        items(pessoas, key = { it }) { p ->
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
    }

    paraRemover?.let { p ->
        AlertDialog(
            onDismissRequest = { paraRemover = null },
            title = { Text("Remover $p?") },
            text = { Text("Os gastos já lançados dela continuam salvos.") },
            confirmButton = { TextButton(onClick = { onRemover(p); paraRemover = null }) { Text("Remover") } },
            dismissButton = { TextButton(onClick = { paraRemover = null }) { Text("Cancelar") } },
        )
    }
}
