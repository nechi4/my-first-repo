package com.nktai.app.ui.navigation

sealed class Destination(val route: String) {
    data object Home : Destination("home")
    data object Record : Destination("record")
    data object Import : Destination("import")
    data object Settings : Destination("settings")
    data object Detail : Destination("detail/{recordingId}") {
        fun createRoute(recordingId: String) = "detail/$recordingId"
        const val ARG_RECORDING_ID = "recordingId"
    }
}
