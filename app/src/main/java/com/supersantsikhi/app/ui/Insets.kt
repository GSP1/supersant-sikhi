package com.supersantsikhi.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only

fun WindowInsets.onlyBottom() = only(WindowInsetsSides.Bottom + WindowInsetsSides.End)
fun WindowInsets.onlyTopStart() = only(WindowInsetsSides.Top + WindowInsetsSides.Start)
