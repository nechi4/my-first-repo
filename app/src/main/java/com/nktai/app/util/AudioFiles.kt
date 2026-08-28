package com.nktai.app.util

import android.content.Context
import java.io.File

object AudioFiles {
    fun recordingsDir(context: Context): File =
        File(context.filesDir, "recordings").apply { mkdirs() }

    fun newRecordingFile(context: Context, recordingId: String): File =
        File(recordingsDir(context), "$recordingId.m4a")
}
