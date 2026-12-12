package br.com.quemgastou.dados

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

object PdfTexto {
    /** Extrai o texto do PDF. Muitos bancos protegem a fatura com senha (ex.: dígitos do CPF). */
    fun extrair(context: Context, uri: Uri, senha: String): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        val entrada = context.contentResolver.openInputStream(uri)
            ?: error("Não consegui abrir o arquivo.")
        return entrada.use { input ->
            PDDocument.load(input, senha).use { doc ->
                PDFTextStripper().apply { sortByPosition = true }.getText(doc)
            }
        }
    }
}
