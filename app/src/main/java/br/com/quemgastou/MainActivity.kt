package br.com.quemgastou

import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import br.com.quemgastou.ui.TelaCartao
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import br.com.quemgastou.dados.Armazenamento
import br.com.quemgastou.ui.ESQUEMA
import br.com.quemgastou.ui.TelaFaturas
import br.com.quemgastou.ui.TelaGastos
import br.com.quemgastou.ui.TelaPainel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val armazenamento = Armazenamento(applicationContext)
        setContent {
            MaterialTheme(colorScheme = ESQUEMA) {
                App(armazenamento)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(dados: Armazenamento) {
    val estado by dados.estado.collectAsState()
    val cartao = estado.cartao
    val pessoas = cartao.pessoas
    val gastos = estado.gastosDoCartao
    val faturas = estado.faturasDoCartao
    // Sem pessoas cadastradas, abre direto na aba Cartão.
    var aba by rememberSaveable { mutableIntStateOf(if (pessoas.isEmpty()) 3 else 0) }
    var faturaAberta by rememberSaveable { mutableStateOf<String?>(null) }
    var menuCartoes by remember { mutableStateOf(false) }
    var novoCartao by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Box {
                    Row(
                        Modifier.clickable { menuCartoes = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(cartao.nome)
                            Text("Quem Gastou?", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.ArrowDropDown, "Trocar cartão")
                    }
                    DropdownMenu(expanded = menuCartoes, onDismissRequest = { menuCartoes = false }) {
                        estado.cartoes.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.nome + if (c.id == cartao.id) "  ✓" else "") },
                                onClick = {
                                    dados.selecionarCartao(c.id)
                                    faturaAberta = null
                                    menuCartoes = false
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("+ Novo cartão") },
                            onClick = { menuCartoes = false; novoCartao = true },
                        )
                    }
                }
            })
        },
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple("Início", Icons.Default.Home, 0),
                    Triple("Gastos", Icons.Default.ShoppingCart, 1),
                    Triple("Faturas", Icons.Default.DateRange, 2),
                    Triple("Cartão", Icons.Default.Settings, 3),
                ).forEach { (rotulo, icone, i) ->
                    NavigationBarItem(
                        selected = aba == i, onClick = { aba = i; if (i == 2) faturaAberta = null },
                        icon = { Icon(icone, null) }, label = { Text(rotulo) },
                    )
                }
            }
        },
    ) { padding ->
        // key(cartao.id): ao trocar de cartão, cada tela começa do zero.
        key(cartao.id) {
            Box(Modifier.padding(padding)) {
                when (aba) {
                    0 -> TelaPainel(
                        cartao = cartao,
                        pessoas = pessoas,
                        gastos = gastos,
                        faturas = faturas,
                        onNovoGasto = dados::adicionarGasto,
                        onAbrirFatura = { id -> faturaAberta = id; aba = 2 },
                        onIrParaPessoas = { aba = 3 },
                    )
                    1 -> TelaGastos(
                        cartao = cartao,
                        pessoas = pessoas,
                        gastos = gastos,
                        onAdicionar = dados::adicionarGasto,
                        onExcluir = dados::excluirGasto,
                        onIrParaPessoas = { aba = 3 },
                    )
                    2 -> TelaFaturas(
                        cartao = cartao,
                        pessoas = pessoas,
                        gastos = gastos,
                        faturas = faturas,
                        onSalvarFatura = dados::salvarFatura,
                        onDono = dados::definirDono,
                        onExcluir = dados::excluirFatura,
                        abertaId = faturaAberta,
                        onAbrir = { faturaAberta = it },
                    )
                    else -> TelaCartao(
                        cartao = cartao,
                        podeExcluir = estado.cartoes.size > 1,
                        gastos = gastos,
                        onSalvar = dados::editarCartao,
                        onExcluirCartao = dados::excluirCartaoAtual,
                        onAdicionarPessoa = dados::adicionarPessoa,
                        onRemoverPessoa = dados::removerPessoa,
                    )
                }
            }
        }
    }

    if (novoCartao) {
        var nome by remember { mutableStateOf("Cartão ${estado.cartoes.size + 1}") }
        AlertDialog(
            onDismissRequest = { novoCartao = false },
            title = { Text("Novo cartão") },
            text = {
                OutlinedTextField(
                    value = nome, onValueChange = { nome = it.take(25) },
                    label = { Text("Nome do cartão") }, singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dados.criarCartao(nome.trim().ifEmpty { "Cartão ${estado.cartoes.size + 1}" })
                    novoCartao = false
                    faturaAberta = null
                    aba = 3 // já abre a configuração dele
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { novoCartao = false }) { Text("Cancelar") } },
        )
    }
}
