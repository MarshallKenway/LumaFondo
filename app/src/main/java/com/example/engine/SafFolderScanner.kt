package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScannedImage(
    val uri: String,
    val displayName: String
)

object SafFolderScanner {

    fun extractFolderName(context: Context, treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val nameFromQuery = context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (!nameFromQuery.isNullOrBlank()) {
                nameFromQuery
            } else {
                docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Carpeta de fotos" }
            }
        } catch (_: Exception) {
            treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?.ifBlank { "Carpeta de fotos" } ?: "Carpeta de fotos"
        }
    }

    suspend fun scanImagesInTree(
        context: Context,
        treeUri: Uri,
        maxImages: Int = 200
    ): List<ScannedImage> = withContext(Dispatchers.IO) {
        val result = mutableListOf<ScannedImage>()
        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            scanDirectoryRecursive(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                depth = 0,
                maxDepth = 1,
                maxImages = maxImages,
                output = result
            )
        } catch (_: Exception) {
            // Permission may have been revoked or URI unavailable
        }
        result
    }

    private fun scanDirectoryRecursive(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        maxDepth: Int,
        maxImages: Int,
        output: MutableList<ScannedImage>
    ) {
        if (output.size >= maxImages || depth > maxDepth) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (cursor.moveToNext() && output.size < maxImages) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "Imagen"
                val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null).orEmpty()

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (depth < maxDepth) {
                        scanDirectoryRecursive(
                            context,
                            treeUri,
                            docId,
                            depth + 1,
                            maxDepth,
                            maxImages,
                            output
                        )
                    }
                } else if (mime.startsWith("image/")) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    output.add(ScannedImage(uri = docUri.toString(), displayName = name))
                }
            }
        }
    }

    fun getDisplayNameForUri(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Foto de galería"
        } catch (_: Exception) {
            "Foto de galería"
        }
    }
}
