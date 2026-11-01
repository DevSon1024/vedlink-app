package com.devson.vedlink.data.receiver

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.devson.vedlink.MainActivity
import com.devson.vedlink.domain.model.SaveStatus
import com.devson.vedlink.domain.usecase.CreateNoteUseCase
import com.devson.vedlink.domain.usecase.SaveLinkUseCase
import com.devson.vedlink.domain.usecase.capture.ClassifyInputUseCase
import com.devson.vedlink.domain.usecase.capture.InputClassification
import com.devson.vedlink.domain.usecase.capture.SaveMultipleLinksUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class LinkReceiverActivity : ComponentActivity() {

    @Inject
    lateinit var classifyInputUseCase: ClassifyInputUseCase

    @Inject
    lateinit var saveLinkUseCase: SaveLinkUseCase

    @Inject
    lateinit var saveMultipleLinksUseCase: SaveMultipleLinksUseCase

    @Inject
    lateinit var createNoteUseCase: CreateNoteUseCase

    private var isProcessed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (isProcessed) return
        if (intent == null) {
            finish()
            return
        }

        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
            finish()
            return
        }

        isProcessed = true

        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: intent.getStringExtra(Intent.EXTRA_TITLE)

        val textParts = mutableListOf<String>()
        val mediaUris = mutableListOf<String>()

        // 1. Process single-send extras
        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { textParts.add(it) }
        if (textParts.isEmpty()) {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { textParts.add(it.toString()) }
        }

        // 2. Process multiple-send extras
        intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.let { textParts.addAll(it) }
        intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.forEach { textParts.add(it.toString()) }

        // 3. Process stream URIs
        @Suppress("DEPRECATION")
        val singleStream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }
        singleStream?.let { mediaUris.add(it.toString()) }

        @Suppress("DEPRECATION")
        val streamList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
        streamList?.forEach { uri -> uri?.let { mediaUris.add(it.toString()) } }

        // 4. Inspect ClipData fallback
        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i)
                item.text?.let { textParts.add(it.toString()) }
                item.uri?.let { mediaUris.add(it.toString()) }
            }
        }

        val combinedRawText = textParts.distinct().joinToString("\n\n").trim()

        val classification = classifyInputUseCase(
            rawText = combinedRawText,
            subject = subject,
            mediaUris = mediaUris.distinct()
        )

        lifecycleScope.launch(Dispatchers.IO) {
            when (classification) {
                is InputClassification.PureUrl -> {
                    // Case A: Pure URL -> Save LinkEntity, do NOT create NoteEntity, show "Link saved Successfully", navigate to LinkDetails
                    try {
                        val result = saveLinkUseCase(
                            url = classification.url,
                            title = classification.automatedTitle,
                            checkDuplicate = true
                        )
                        result.onSuccess { saveResult ->
                            withContext(Dispatchers.Main) {
                                val toastMsg = when (saveResult.status) {
                                    SaveStatus.ALREADY_EXISTS -> "Link already exists in library"
                                    else -> "Link saved Successfully"
                                }
                                Toast.makeText(this@LinkReceiverActivity, toastMsg, Toast.LENGTH_SHORT).show()

                                val mainIntent = Intent(this@LinkReceiverActivity, MainActivity::class.java).apply {
                                    this.action = Intent.ACTION_VIEW
                                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_NAVIGATE_LINK_ID, saveResult.linkId.toInt())
                                }
                                startActivity(mainIntent)
                                finish()
                            }
                        }.onFailure { err ->
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LinkReceiverActivity, "Failed to save link: ${err.message ?: "Invalid URL"}", Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LinkReceiverActivity, "Error saving link: ${e.message}", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                is InputClassification.UrlWithText -> {
                    // Case B: URL with text -> Create NoteEntity, preserve all content, extract URL and preview, navigate to Note Editor
                    try {
                        val noteResult = createNoteUseCase(
                            title = classification.suggestedTitle ?: "",
                            content = classification.fullContent
                        )

                        // Also extract URL and create link preview record asynchronously
                        try {
                            saveLinkUseCase(
                                url = classification.url,
                                noteBodyMarkdown = classification.fullContent,
                                checkDuplicate = true
                            )
                        } catch (ignored: Exception) {}

                        noteResult.onSuccess { createdNote ->
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LinkReceiverActivity, "Note saved successfully", Toast.LENGTH_SHORT).show()

                                val mainIntent = Intent(this@LinkReceiverActivity, MainActivity::class.java).apply {
                                    this.action = Intent.ACTION_VIEW
                                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_NAVIGATE_NOTE_ID, createdNote.id)
                                }
                                startActivity(mainIntent)
                                finish()
                            }
                        }.onFailure { err ->
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LinkReceiverActivity, "Failed to save note: ${err.message}", Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LinkReceiverActivity, "Error saving note: ${e.message}", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                is InputClassification.PlainText -> {
                    // Case C: Plain text -> Create standalone note, open Note Editor
                    try {
                        val noteResult = createNoteUseCase(
                            title = classification.suggestedTitle ?: "",
                            content = classification.content
                        )
                        noteResult.onSuccess { createdNote ->
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LinkReceiverActivity, "Note saved successfully", Toast.LENGTH_SHORT).show()

                                val mainIntent = Intent(this@LinkReceiverActivity, MainActivity::class.java).apply {
                                    this.action = Intent.ACTION_VIEW
                                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_NAVIGATE_NOTE_ID, createdNote.id)
                                }
                                startActivity(mainIntent)
                                finish()
                            }
                        }.onFailure { err ->
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LinkReceiverActivity, "Failed to save note: ${err.message}", Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LinkReceiverActivity, "Error saving note: ${e.message}", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                is InputClassification.MultipleUrls -> {
                    try {
                        val batchResult = saveMultipleLinksUseCase(
                            urls = classification.urls,
                            noteContext = classification.remainingText.takeIf { it.isNotBlank() }
                        )
                        withContext(Dispatchers.Main) {
                            val msg = when {
                                batchResult.savedCount > 0 -> "${batchResult.savedCount} link(s) saved"
                                batchResult.alreadyExistingCount > 0 -> "All links already exist in library"
                                else -> "Failed to save links"
                            }
                            Toast.makeText(this@LinkReceiverActivity, msg, Toast.LENGTH_SHORT).show()

                            val mainIntent = Intent(this@LinkReceiverActivity, MainActivity::class.java).apply {
                                this.action = Intent.ACTION_VIEW
                                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            startActivity(mainIntent)
                            finish()
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LinkReceiverActivity, "Error saving links: ${e.message}", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
                is InputClassification.Empty -> {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@LinkReceiverActivity, "No valid content to save", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }
        }
    }
}