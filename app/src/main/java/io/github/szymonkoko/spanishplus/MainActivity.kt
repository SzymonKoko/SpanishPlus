package io.github.szymonkoko.spanishplus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.szymonkoko.spanishplus.ui.SpanishPlusApp
import io.github.szymonkoko.spanishplus.ui.theme.SpanishPlusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = (application as SpanishPlusApplication).userPreferencesRepository
        setContent {
            SpanishPlusTheme {
                SpanishPlusApp(userPreferencesRepository = repository)
            }
        }
    }
}
