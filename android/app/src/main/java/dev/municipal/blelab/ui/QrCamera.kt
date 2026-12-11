package dev.municipal.blelab.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

fun BitMatrix.toQrBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    for (y in 0 until height) {
        for (x in 0 until width) {
            bitmap.setPixel(x, y, if (get(x, y)) Color.BLACK else Color.WHITE)
        }
    }
    return bitmap
}

@Composable
fun QrImage(text: String, modifier: Modifier = Modifier) {
    val bitmap = remember(text) { QrMatrix.encode(text).toQrBitmap().asImageBitmap() }
    Image(bitmap = bitmap, contentDescription = "QR del kiosco", modifier = modifier, filterQuality = FilterQuality.None)
}

@Composable
fun QrCamera(onText: (String) -> Unit, modifier: Modifier = Modifier, onError: () -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnText by rememberUpdatedState(onText)
    val informarError by rememberUpdatedState(onError)
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    AndroidView(modifier = modifier, factory = { previewView })
    DisposableEffect(previewView, lifecycleOwner) {
        val ejecutorPrincipal = ContextCompat.getMainExecutor(context)
        val ejecutorAnalisis = Executors.newSingleThreadExecutor()
        val decodificador = DecodificadorQrReutilizable()
        val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        var boundProvider: ProcessCameraProvider? = null
        var disposed = false
        analysis.setAnalyzer(ejecutorAnalisis) { image ->
            val result = try {
                decodificador.decodificar(image)
            } finally {
                image.close()
            }
            if (!disposed && result != null) {
                ejecutorPrincipal.execute {
                    if (!disposed) currentOnText(result)
                }
            }
        }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (disposed) return@addListener
            try {
                val provider = future.get()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                boundProvider = provider
            } catch (_: Exception) {
                informarError()
            }
        }, ejecutorPrincipal)
        onDispose {
            disposed = true
            analysis.clearAnalyzer()
            boundProvider?.unbind(preview, analysis)
            ejecutorAnalisis.shutdown()
        }
    }
}

private class DecodificadorQrReutilizable {
    private val lector = QRCodeReader()
    private var bufer = ByteArray(0)

    fun decodificar(image: ImageProxy): String? {
        val plane = image.planes.firstOrNull() ?: return null
        if (plane.pixelStride != 1) return null
        val buffer = plane.buffer
        val cantidad = buffer.remaining()
        if (bufer.size != cantidad) {
            bufer = ByteArray(cantidad)
        }
        buffer.get(bufer)
        return try {
            val source = PlanarYUVLuminanceSource(
                bufer,
                plane.rowStride,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false,
            )
            lector.decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            null
        } finally {
            lector.reset()
        }
    }
}

internal fun decodeQr(image: ImageProxy): String? = DecodificadorQrReutilizable().decodificar(image)
