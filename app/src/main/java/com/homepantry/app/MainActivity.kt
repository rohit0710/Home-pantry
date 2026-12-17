package com.homepantry.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.homepantry.app.data.AppDatabase
import com.homepantry.app.data.Repository
import com.homepantry.app.ui.App
import com.homepantry.app.ui.HomePantryTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = Repository(AppDatabase.get(this))
        lifecycleScope.launch { repo.seedIfEmpty() }
        setContent {
            HomePantryTheme { App(repo) }
        }
    }
}
