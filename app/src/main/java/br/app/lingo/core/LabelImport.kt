package br.app.lingo.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import br.app.lingo.domain.nutrition.Food
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID

class LocalJsonDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

fun readLabel(context: Context, uri: Uri): Food {
    val data = context.contentResolver.openInputStream(uri)?.use { stream ->
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(result.size()+n <= 65536)
            result.write(buffer,0,n)
        }
        result.toString(Charsets.UTF_8.name())
    } ?: throw IllegalArgumentException("Arquivo indisponível")
    val json=JSONObject(data)
    val label=json.getString("nome").trim()
    val portion=json.getDouble("porcao_g")
    val source=json.getString("fonte").trim()
    require(label.length in 1..120 && source.length in 1..240 && portion.isFinite() && portion>0)
    val numbers=json.getJSONObject("nutrientes")
    val values=listOf("kcal","proteina_g","carboidrato_g","gordura_g","fibra_g").map { key ->
        if (numbers.isNull(key)) "?" else numbers.getString(key).trim().replace(',', '.')
    }
    return Food(id="label-"+UUID.randomUUID(), name=label, category="Rótulo pessoal",
        preparation=json.optString("preparo","Conforme rótulo"),source=source,code="rótulo",
        version=json.optString("versao","1"),url="",referenceGrams=portion,values=values,
        carbMethod=json.optString("metodo_carboidrato","unknown"))
}
