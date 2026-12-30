package uk.heatherherbert.outofshot.ui.picker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.heatherherbert.outofshot.data.media.DeviceMediaItem
import uk.heatherherbert.outofshot.data.media.LocalMediaScanner
import uk.heatherherbert.outofshot.data.media.MediaPickerFilter

/** UI state for the in-app Media Picker grid. */
data class MediaPickerUiState(
    val filter: MediaPickerFilter = MediaPickerFilter.VIDEO,
    val selectedAlbum: String = "Recent",
    val albums: List<String> = listOf("Recent"),
    val allItems: List<DeviceMediaItem> = emptyList(),
    val selectedItems: List<DeviceMediaItem> = emptyList(),
    val isLoading: Boolean = false,
) {
    /** Items filtered by [selectedAlbum]. */
    val items: List<DeviceMediaItem>
        get() = if (selectedAlbum == "Recent") {
            allItems
        } else {
            allItems.filter { it.bucketName == selectedAlbum }
        }
}

/** ViewModel backing the in-app Video/Photo/All Media Picker. */
@HiltViewModel
class MediaPickerViewModel @Inject constructor(private val scanner: LocalMediaScanner) :
    ViewModel() {
    private val _uiState = MutableStateFlow(MediaPickerUiState())

    /** Current picker state. */
    val uiState: StateFlow<MediaPickerUiState> = _uiState.asStateFlow()

    /** Loads visual media from MediaStore for [filter]. */
    fun loadMedia(filter: MediaPickerFilter = _uiState.value.filter) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(filter = filter, isLoading = true)
            val items = scanner.loadVisualMedia(filter)
            val discoveredAlbums = listOf("Recent") +
                items.map { it.bucketName }.filter { it.isNotBlank() }.distinct().sorted()
            _uiState.value = _uiState.value.copy(
                allItems = items,
                albums = discoveredAlbums,
                selectedAlbum = if (_uiState.value.selectedAlbum in discoveredAlbums) {
                    _uiState.value.selectedAlbum
                } else {
                    "Recent"
                },
                isLoading = false,
            )
        }
    }

    /** Filters the visible picker grid to [albumName] (or `"Recent"` for all). */
    fun selectAlbum(albumName: String) {
        _uiState.value = _uiState.value.copy(selectedAlbum = albumName)
    }

    /** Toggles selection membership for [item] while preserving selection order. */
    fun toggleSelection(item: DeviceMediaItem) {
        val current = _uiState.value.selectedItems
        val updated = if (current.any { it.uriString == item.uriString }) {
            current.filterNot { it.uriString == item.uriString }
        } else {
            current + item
        }
        _uiState.value = _uiState.value.copy(selectedItems = updated)
    }

    /** Clears all currently selected media items. */
    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedItems = emptyList())
    }
}
