package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "MapAiEnhancer"
private const val ENHANCE_TIMEOUT_MS = 60_000L

sealed interface AiEnhanceUiState {
    data object Idle : AiEnhanceUiState
    data object Capturing : AiEnhanceUiState
    data class Loading(
        val originalBitmap: Bitmap,
        val modeLabel: String,
        val isLocalMode: Boolean = true,
    ) : AiEnhanceUiState
    data class Success(
        val originalBitmap: Bitmap,
        val enhancedBitmap: Bitmap,
        val modeLabel: String,
        val isLocalMode: Boolean = true,
        val preset: LocalEnhancePreset = LocalEnhancePreset.SHARP,
    ) : AiEnhanceUiState
    data class Error(
        val originalBitmap: Bitmap?,
        val message: String,
        val fromAiCloud: Boolean = false,
    ) : AiEnhanceUiState
}

class MapAiEnhancer {
    // Lazily initialized so Firebase.ai is only resolved when the user triggers enhancement.
    private val imageModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config,
        )
    }

    suspend fun enhanceMapSnapshot(
        originalBitmap: Bitmap,
        isCartoonMode: Boolean,
        isSatellite3dMode: Boolean,
    ): Bitmap {
        val instruction = when {
            isCartoonMode -> """
                Enhance and sharpen this 3D cartoon diorama map screenshot into a crisp, vibrant, ultra-clean high-definition 3D miniature visualization.
                Keep EVERY single building, road, park, tree, water body, and camera angle in the EXACT same position, proportion, and layout.
                Do not add, remove, move, or invent new buildings or roads. Improve only sharpness, lighting smoothness, surface clarity, and edge definition.
            """.trimIndent()
            isSatellite3dMode -> """
                Faithfully upscale, denoise, and sharpen this aerial satellite imagery with translucent 3D building overlays into a crisp, high-clarity architectural aerial view.
                Strictly preserve the EXACT position, geometry, footprint, and layout of every single building, roof, road, tree, and 3D extrusion.
                Do NOT invent, move, add, or remove any buildings, vehicles, or roads. Focus solely on removing blur/compression noise, sharpening edges, restoring natural daylight clarity, and keeping the translucent 3D buildings crisp.
            """.trimIndent()
            else -> """
                Faithfully upscale, denoise, and sharpen this aerial satellite map image into a clear, crisp, high-resolution daylight aerial photograph.
                Strictly preserve the EXACT position, shape, orientation, and layout of every building roof, road, path, tree, and land boundary.
                Do NOT invent, move, add, or remove any objects. Only remove pixelation, compression artifacts, and haze while sharpening real edges and natural colors.
            """.trimIndent()
        }

        try {
            val response = withTimeout(ENHANCE_TIMEOUT_MS) {
                imageModel.generateContent(
                    content {
                        image(originalBitmap)
                        text(instruction)
                    },
                )
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            return imagePart?.image
                ?: throw IllegalStateException("AI tidak mengembalikan gambar hasil. Coba lagi pada area lain.")
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image enhancement timed out after ${ENHANCE_TIMEOUT_MS}ms", e)
            throw IllegalStateException("Proses AI melebihi batas waktu 60 detik. Periksa koneksi internet dan coba lagi.", e)
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI image enhancement quota exceeded", e)
            throw IllegalStateException("Kuota AI tercapai atau memerlukan paket Firebase Blaze untuk fitur edit gambar.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image enhancement failed", e)
            val raw = e.localizedMessage.orEmpty()
            val lower = raw.lowercase()
            val friendly = when {
                "firebaseapp is not initialized" in lower || "no default options" in lower ->
                    "Konfigurasi Firebase (app/google-services.json) tidak ikut terpaket di APK ini. Gunakan APK langsung dari AI Studio atau pastikan app/google-services.json / secret GOOGLE_SERVICES_JSON_BASE64 tersedia saat build GitHub Actions."
                "app check" in lower || "403" in lower || "attestation" in lower || "recaptcha" in lower ->
                    "Verifikasi App Check ditolak ($raw). Pastikan APK dibangun ulang dari GitHub terbaru dengan debug.keystore.base64 yang sesuai."
                "billing" in lower || "blaze" in lower || "paid" in lower || "quota" in lower || "429" in lower ->
                    "Fitur edit gambar AI memerlukan kuota aktif / paket Firebase Blaze ($raw)."
                "not found" in lower || "404" in lower || "unsupported" in lower ->
                    "Model gambar AI belum tersedia pada proyek Firebase Anda ($raw)."
                raw.isNotBlank() ->
                    "Gagal memperjelas gambar dengan AI: $raw"
                else ->
                    "Gagal memperjelas gambar dengan AI."
            }
            throw IllegalStateException(friendly, e)
        }
    }

    companion object {
        fun decodeDataUrlToBitmap(dataUrl: String): Bitmap? {
            return runCatching {
                val base64Part = dataUrl.substringAfter("base64,", "")
                if (base64Part.isEmpty()) return@runCatching null
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
}
