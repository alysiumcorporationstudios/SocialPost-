package app.socialpost.android.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.network.SupabaseConfig
import app.socialpost.android.data.local.UserPreferencesDataStore
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.DiscoverBundle
import app.socialpost.android.domain.model.SearchResult
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiscoverUiState(
    val bundle: DiscoverBundle = DiscoverBundle(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isConfigured: Boolean = SupabaseConfig.isConfigured
)

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val repository: DiscoveryAndSafetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    init {
        loadDiscover()
    }

    fun loadDiscover() {
        if (!_uiState.value.isConfigured) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getDiscover()) {
                is AppResult.Success -> _uiState.update { it.copy(bundle = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }
}

data class SearchUiState(
    val query: String = "",
    val selectedAccountType: String? = null,
    val selectedCategorySlug: String? = null,
    val categories: List<Category> = emptyList(),
    val results: SearchResult = SearchResult(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val discoveryRepository: DiscoveryAndSafetyRepository,
    private val profileRepository: ProfileRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<String>> = preferences.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            when (val res = profileRepository.getCategories()) {
                is AppResult.Success -> _uiState.update { it.copy(categories = res.data) }
                is AppResult.Error -> Unit
            }
        }
    }

    fun applyInitialFilters(query: String, categorySlug: String) {
        if (query.isBlank() && categorySlug.isBlank()) return
        _uiState.update {
            it.copy(
                query = query,
                selectedCategorySlug = categorySlug.ifBlank { null }
            )
        }
        executeSearch()
    }

    fun updateQuery(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun selectAccountType(type: String?) {
        _uiState.update { it.copy(selectedAccountType = if (it.selectedAccountType == type) null else type) }
        executeSearch()
    }

    fun selectCategorySlug(slug: String?) {
        _uiState.update { it.copy(selectedCategorySlug = if (it.selectedCategorySlug == slug) null else slug) }
        executeSearch()
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferences.clearRecentSearches() }
    }

    fun executeSearch() {
        val state = _uiState.value
        if (state.query.isBlank() && state.selectedAccountType == null && state.selectedCategorySlug == null) {
            return
        }
        viewModelScope.launch {
            if (state.query.isNotBlank()) preferences.addRecentSearch(state.query)
            _uiState.update { it.copy(isSearching = true, errorMessage = null) }
            when (val res = discoveryRepository.search(state.query, state.selectedAccountType, state.selectedCategorySlug)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(results = res.data, isSearching = false, hasSearched = true)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSearching = false, hasSearched = true, errorMessage = res.message)
                }
            }
        }
    }
}
