package com.blackjack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blackjack.ui.BlackjackApp
import com.blackjack.ui.BlackjackViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: BlackjackViewModel = viewModel(factory = BlackjackViewModel.Factory)
            BlackjackApp(vm)
        }
    }
}
