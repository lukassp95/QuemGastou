package br.com.quemgastou.ui

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Cor de cada pessoa: fundo claro, texto escuro e cor forte (barra). */
data class CorPessoa(val fundo: Color, val texto: Color, val forte: Color)

private val PALETA = listOf(
    CorPessoa(Color(0xFFEEEDFE), Color(0xFF3C3489), Color(0xFF7F77DD)), // roxo
    CorPessoa(Color(0xFFE1F5EE), Color(0xFF085041), Color(0xFF1D9E75)), // verde-água
    CorPessoa(Color(0xFFFAECE7), Color(0xFF712B13), Color(0xFFD85A30)), // coral
    CorPessoa(Color(0xFFFBEAF0), Color(0xFF72243E), Color(0xFFD4537E)), // rosa
    CorPessoa(Color(0xFFFAEEDA), Color(0xFF633806), Color(0xFFBA7517)), // âmbar
    CorPessoa(Color(0xFFE6F1FB), Color(0xFF0C447C), Color(0xFF378ADD)), // azul
)
val COR_SEM_DONO = CorPessoa(Color(0xFFF1EFE8), Color(0xFF444441), Color(0xFFB4B2A9))

fun corDaPessoa(pessoas: List<String>, nome: String): CorPessoa {
    val i = pessoas.indexOf(nome)
    return if (i < 0) COR_SEM_DONO else PALETA[i % PALETA.size]
}

val ROXO = Color(0xFF534AB7)
val ESQUEMA = lightColorScheme(
    primary = ROXO,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEEDFE),
    onPrimaryContainer = Color(0xFF26215C),
    secondaryContainer = Color(0xFFEEEDFE),
    onSecondaryContainer = Color(0xFF26215C),
)
