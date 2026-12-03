package com.repwise.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand

/** The same account and settings button at the top of every main screen. */
@Composable
fun AccountButton(onClick: () -> Unit, tint: Color = Brand.Ink) {
    IconButton(onClick = onClick) { Icon(Icons.Filled.AccountCircle, contentDescription = tr("Account and settings"), tint = tint) }
}
