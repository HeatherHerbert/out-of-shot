package uk.heatherherbert.outofshot.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uk.heatherherbert.outofshot.data.preferences.PromoPreferences
import uk.heatherherbert.outofshot.data.repository.DraftRepository
import uk.heatherherbert.outofshot.data.repository.DraftSummary

/** ViewModel backing the Drafts Home screen. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val draftRepository: DraftRepository,
    private val promoPreferences: PromoPreferences,
) : ViewModel() {
    /** Observable list of saved project drafts, most recently edited first. */
    val drafts: StateFlow<List<DraftSummary>> = draftRepository.observeDrafts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    /** True once the user hits the 5th app launch and has not yet seen the Teleprompter pop-up. */
    val showTeleprompterPromo: StateFlow<Boolean> = promoPreferences.showTeleprompterPromo

    /** Dismisses the one-time Teleprompter recommendation pop-up. */
    fun dismissTeleprompterPromo() {
        promoPreferences.dismissTeleprompterPromo()
    }

    /** Renames an existing draft. */
    fun renameDraft(draftId: String, newTitle: String) {
        viewModelScope.launch {
            draftRepository.renameDraft(draftId, newTitle)
        }
    }

    /** Duplicates an existing draft. */
    fun duplicateDraft(draftId: String) {
        viewModelScope.launch {
            draftRepository.duplicateDraft(draftId)
        }
    }

    /** Deletes a draft without removing source media files. */
    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            draftRepository.deleteDraft(draftId)
        }
    }
}
