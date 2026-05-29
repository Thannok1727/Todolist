package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.ZenRepository
import com.example.ui.ZenApp
import com.example.ui.ZenViewModel
import com.example.ui.ZenViewModelFactory
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Setup repository & ViewModel securely
        val repository = ZenRepository(applicationContext)
        val viewModelFactory = ZenViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, viewModelFactory)[ZenViewModel::class.java]

        setContent {
            MyApplicationTheme {
                ZenApp(viewModel = viewModel)
            }
        }
    }
}
