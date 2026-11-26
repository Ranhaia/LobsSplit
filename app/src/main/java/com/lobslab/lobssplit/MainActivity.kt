package com.lobslab.lobssplit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lobslab.lobssplit.core.ui.theme.LobsSplitTheme
import com.lobslab.lobssplit.ui.LobsSplitRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LobsSplitTheme {
                LobsSplitRoot()
            }
        }
    }
}
