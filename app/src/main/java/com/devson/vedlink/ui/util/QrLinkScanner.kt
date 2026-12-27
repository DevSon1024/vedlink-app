package com.devson.vedlink.ui.util

import android.content.Context
import com.devson.vedlink.data.network.UrlSanitizer
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Zero-bloat QR code scanner backed by Google Play Services Code Scanner.
 * Requires no CAMERA permission or CameraX dependency.
 */
object QrLinkScanner {

    private val defaultSanitizer = UrlSanitizer()

    private val scannerOptions: GmsBarcodeScannerOptions by lazy {
        GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
    }

    fun scanQrUrl(
        context: Context,
        onUrlScanned: (String) -> Unit,
        onNonUrlScanned: (String) -> Unit,
        onError: (String) -> Unit,
        urlSanitizer: UrlSanitizer = defaultSanitizer
    ) {
        val scanner = runCatching {
            GmsBarcodeScanning.getClient(context, scannerOptions)
        }.getOrElse {
            onError("QR scanner is unavailable on this device.")
            return
        }

        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isEmpty()) return@addOnSuccessListener

                val sanitizedUrl = urlSanitizer.extractFirstUrl(raw)
                if (sanitizedUrl != null) {
                    onUrlScanned(sanitizedUrl)
                } else {
                    onNonUrlScanned(raw)
                }
            }
            .addOnCanceledListener {
                // User cancelled scan; do nothing silently.
            }
            .addOnFailureListener { exception ->
                onError(friendlyErrorMessage(exception))
            }
    }

    private fun friendlyErrorMessage(exception: Exception): String {
        val mlKitCode = (exception as? MlKitException)?.errorCode
        return when (mlKitCode) {
            MlKitException.UNAVAILABLE,
            MlKitException.NOT_FOUND ->
                "Google Play Services scanner is still downloading or unavailable. Try again shortly."
            else -> {
                val msg = exception.localizedMessage.orEmpty()
                if (msg.contains("waiting for the barcode", ignoreCase = true) ||
                    msg.contains("module", ignoreCase = true)
                ) {
                    "Scanner module is still downloading via Google Play Services. Please try again in a moment."
                } else {
                    "Unable to start QR scanner. Make sure Google Play Services is up to date."
                }
            }
        }
    }
}
