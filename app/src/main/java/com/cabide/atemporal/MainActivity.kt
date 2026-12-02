package com.cabide.atemporal

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import kotlin.math.max

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var fotoCameraFile: File? = null
    private var cameraPending = false

    /** Callback do input type=file da galeria, guardado até a foto ser escolhida. */
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    /** URI da última arte salva, para abrir na galeria pelo botão "Ver arte". */
    private var ultimaArteUri: Uri? = null

    companion object {
        private const val REQ_CAMERA = 1001
        private const val REQ_PERMISSAO_CAMERA = 1002
        private const val REQ_GALERIA = 1003
        private const val MAX_LADO = 1600
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            // Permite que o JS do arquivo local chame a API do Gemini (evita bloqueio CORS).
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(false)
        }
        webView.webViewClient = WebViewClient()

        // Permite que o <input type="file"> abra a galeria do aparelho.
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                // Cancela qualquer escolha anterior ainda pendente.
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback

                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                startActivityForResult(
                    Intent.createChooser(intent, "Escolher foto da galeria"),
                    REQ_GALERIA
                )
                return true
            }
        }

        webView.addJavascriptInterface(GalleryBridge(), "Galeria")
        webView.addJavascriptInterface(CameraBridge(), "Camera")

        webView.loadUrl("file:///android_asset/index.html")
    }

    /** Restaura o callback quando a Activity é recriada (giro de tela, por exemplo). */
    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        // Nada a restaurar: o callback é recriado pelo WebView ao abrir o seletor.
    }

    private fun avaliarJs(script: String) {
        webView.evaluateJavascript(script, null)
    }

    private fun abrirCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPending = true
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_PERMISSAO_CAMERA)
            return
        }
        abrirIntentCamera()
    }

    private fun abrirIntentCamera() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) == null) {
            avaliarJs("window.onFotoCancelada && window.onFotoCancelada()")
            Toast.makeText(this, "Nenhum aplicativo de câmera encontrado.", Toast.LENGTH_LONG).show()
            return
        }

        val arquivo = File(cacheDir, "foto_roupa_${System.currentTimeMillis()}.jpg")
        fotoCameraFile = arquivo
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", arquivo)
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivityForResult(intent, REQ_CAMERA)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMISSAO_CAMERA) return

        cameraPending = false
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            abrirIntentCamera()
        } else {
            avaliarJs("window.onFotoCancelada && window.onFotoCancelada()")
            Toast.makeText(this, "Permissão da câmera negada.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        // Foto escolhida na galeria → devolve o URI para o <input type="file">.
        if (requestCode == REQ_GALERIA) {
            val callback = filePathCallback
            filePathCallback = null
            if (callback != null) {
                val uri = if (resultCode == RESULT_OK) data?.data else null
                callback.onReceiveValue(if (uri != null) arrayOf(uri) else null)
            }
            return
        }

        if (requestCode != REQ_CAMERA) return

        val arquivo = fotoCameraFile
        fotoCameraFile = null

        if (resultCode != RESULT_OK || arquivo == null || !arquivo.exists()) {
            avaliarJs("window.onFotoCancelada && window.onFotoCancelada()")
            return
        }

        try {
            val dataUrl = processarFoto(arquivo)
            avaliarJs("window.onFotoCapturada && window.onFotoCapturada('$dataUrl')")
        } catch (e: Exception) {
            avaliarJs("window.onFotoCancelada && window.onFotoCancelada()")
            Toast.makeText(this, "Não foi possível ler a foto: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            arquivo.delete()
        }
    }

    /** Reduz a foto e corrige a rotação do EXIF antes de enviar ao JavaScript. */
    @Suppress("DEPRECATION")
    private fun processarFoto(arquivo: File): String {
        val orientacao = ExifInterface(arquivo.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val angulo = when (orientacao) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(arquivo.absolutePath, medidas)
        var amostra = 1
        while (max(medidas.outWidth, medidas.outHeight) / amostra / 2 >= MAX_LADO) {
            amostra *= 2
        }

        var bitmap = BitmapFactory.decodeFile(
            arquivo.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = amostra }
        ) ?: throw IllegalArgumentException("Arquivo de imagem inválido.")

        if (angulo != 0f) {
            val matriz = Matrix().apply { postRotate(angulo) }
            val girado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matriz, true)
            if (girado !== bitmap) bitmap.recycle()
            bitmap = girado
        }

        val maiorLado = max(bitmap.width, bitmap.height)
        if (maiorLado > MAX_LADO) {
            val escala = MAX_LADO.toFloat() / maiorLado
            val reduzido = Bitmap.createScaledBitmap(
                bitmap,
                max(1, (bitmap.width * escala).toInt()),
                max(1, (bitmap.height * escala).toInt()),
                true
            )
            if (reduzido !== bitmap) bitmap.recycle()
            bitmap = reduzido
        }

        val saida = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, saida)
        bitmap.recycle()
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(saida.toByteArray())
    }

    /** Ponte chamada pelo JavaScript para abrir a câmera do aparelho. */
    inner class CameraBridge {

        @JavascriptInterface
        fun tirarFoto() {
            runOnUiThread { abrirCamera() }
        }
    }

    /** Ponte chamada pelo JavaScript para salvar a arte em uma pasta da galeria. */
    inner class GalleryBridge {

        /** Abre a última arte salva no visualizador de imagens do celular. */
        @JavascriptInterface
        fun verArte(): String {
            return try {
                val uri = ultimaArteUri
                    ?: return "Nenhuma arte foi salva ainda nesta sessão."
                runOnUiThread {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "image/jpeg")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(intent)
                }
                "OK"
            } catch (e: Exception) {
                "Não foi possível abrir a arte: ${e.message}"
            }
        }

        /** Abre a pasta Pictures/Cabide Atemporal no gerenciador de arquivos. */
        @JavascriptInterface
        fun abrirPasta(): String {
            return try {
                runOnUiThread {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(
                            android.provider.DocumentsContract.buildDocumentUri(
                                "com.android.externalstorage.documents",
                                "primary:Pictures/Cabide Atemporal"
                            ),
                            "vnd.android.document/directory"
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@MainActivity,
                            "Abra Arquivos > Pictures > Cabide Atemporal",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                "OK"
            } catch (e: Exception) {
                "Erro: ${e.message}"
            }
        }

        @JavascriptInterface
        fun salvarNaGaleria(base64: String, nomeArquivo: String): String {
            return try {
                val bytes = Base64.getDecoder().decode(base64)
                val nome = nomeArquivo.ifBlank { "arte_${System.currentTimeMillis()}" }

                val valores = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$nome.jpg")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Cabide Atemporal"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }

                val uri: Uri = contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    valores
                ) ?: return "Não foi possível criar o arquivo na galeria."

                val stream = contentResolver.openOutputStream(uri)
                    ?: return "Não foi possível abrir o arquivo para gravação."
                stream.use { it.write(bytes) }

                valores.clear()
                valores.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, valores, null, null)

                // Guarda a URI para o botão "Ver arte salva" abrir a imagem.
                ultimaArteUri = uri

                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "Salvo em Pictures/Cabide Atemporal",
                        Toast.LENGTH_LONG
                    ).show()
                }
                "OK"
            } catch (e: Exception) {
                "Erro ao salvar: ${e.message}"
            }
        }
    }
}
