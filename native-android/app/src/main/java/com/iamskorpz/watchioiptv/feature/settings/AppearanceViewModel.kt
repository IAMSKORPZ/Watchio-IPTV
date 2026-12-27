package com.iamskorpz.watchioiptv.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository
import com.iamskorpz.watchioiptv.ui.theme.WatchioAppearanceLibrary
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppearanceViewModel(private val repository: WatchioSettingsRepository) : ViewModel() {
    val state = repository.appearanceLibrary.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), WatchioAppearanceLibrary.Default,
    )

    fun select(id: String) {
        val theme = WatchioBuiltInThemes.byId(id) ?: state.value.themes.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { repository.applyTheme(theme) }
    }
}

enum class AppearanceSection(val label: String) {
    Presets("Presets"), Colours("Colours"), Background("Background"), Text("Text"),
    Panels("Panels"), Cards("Cards"), Controls("Buttons / Controls"), Navigation("Navigation"),
    TvFocus("TV Focus"), Layout("Layout"), Effects("Effects / Animation"),
}
