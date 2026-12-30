package com.inkfolio.comicsviewer.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.inkfolio.comicsviewer.data.InkFolioState
import com.inkfolio.comicsviewer.ui.LibraryScreen
import com.inkfolio.comicsviewer.ui.ReaderScreen

@Composable
fun HomePage() {
    val context = LocalContext.current
    val state = remember { InkFolioState(context) }
    val active = state.activeBook()
    if (active != null) {
        ReaderScreen(state, active)
    } else {
        LibraryScreen(state)
    }
}
