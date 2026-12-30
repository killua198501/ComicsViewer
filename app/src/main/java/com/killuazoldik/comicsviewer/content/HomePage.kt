package com.killuazoldik.comicsviewer.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.killuazoldik.comicsviewer.data.InkFolioState
import com.killuazoldik.comicsviewer.ui.LibraryScreen
import com.killuazoldik.comicsviewer.ui.ReaderScreen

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
