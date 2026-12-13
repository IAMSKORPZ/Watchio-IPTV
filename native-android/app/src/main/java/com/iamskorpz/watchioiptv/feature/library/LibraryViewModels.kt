package com.iamskorpz.watchioiptv.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iamskorpz.watchioiptv.data.library.CatalogueChanged
import com.iamskorpz.watchioiptv.data.library.MyListData
import com.iamskorpz.watchioiptv.data.library.MyListRepository
import com.iamskorpz.watchioiptv.data.library.SearchRepository
import com.iamskorpz.watchioiptv.data.library.SearchResults
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.data.library.LibraryFavoriteItem
import com.iamskorpz.watchioiptv.core.model.ProviderId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

enum class SearchStatus { Idle, Searching, Results, NoResults, Error }

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.Global,
    val loading: Boolean = false,
    val results: SearchResults = SearchResults(),
    val status: SearchStatus = SearchStatus.Idle,
    val recentQueries: List<String> = emptyList(),
    val errorMessage: String? = null,
    val activeProviderId: ProviderId? = null,
)

class GlobalSearchViewModel(
    private val repository: SearchRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SearchUiState())
    private var searchJob: Job? = null
    private var requestSerial = 0L
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.activeProviderId.distinctUntilChanged().collectLatest { providerId ->
                requestSerial++
                searchJob?.cancel()

                mutableState.value = mutableState.value.copy(
                    activeProviderId = providerId,
                    recentQueries = emptyList(),
                    results = SearchResults(),
                    status = SearchStatus.Idle,
                    loading = false,
                    errorMessage = null,
                )

                if (mutableState.value.query.isNotBlank()) runSearch()
                val recents = providerId?.let { repository.recentQueries(it) }.orEmpty()
                if (mutableState.value.activeProviderId == providerId) {
                    mutableState.value = mutableState.value.copy(recentQueries = recents)
                }
            }
        }
        viewModelScope.launch {
            repository.catalogueChanges.drop(1).collectLatest { catalogue ->
                if (catalogue.writers == 0) {
                    if (mutableState.value.query.isNotBlank()) runSearch()
                } else {
                    requestSerial++
                    searchJob?.cancel()
                    mutableState.value = mutableState.value.copy(results = SearchResults())
                }
            }
        }
    }

    fun setScope(scope: SearchScope) {
        mutableState.value = mutableState.value.copy(scope = scope)
        runSearch()
    }

    fun setQuery(query: String) {
        mutableState.value = mutableState.value.copy(query = query)
        runSearch()
    }

    private fun runSearch() {
        searchJob?.cancel()
        val request = ++requestSerial
        val snapshot = mutableState.value
        if (snapshot.query.isBlank()) {
            mutableState.value = snapshot.copy(loading = false, results = SearchResults(), status = SearchStatus.Idle, errorMessage = null)
            return
        }
        val providerId = snapshot.activeProviderId
        if (providerId == null) {
            mutableState.value = snapshot.copy(loading = false, results = SearchResults(), status = SearchStatus.Error, errorMessage = "Choose an active provider to search.")
            return
        }
        searchJob = viewModelScope.launch {
            mutableState.value = snapshot.copy(loading = true, status = SearchStatus.Searching, errorMessage = null)
            delay(50L)
            val startedRevision = repository.awaitCatalogueRevision()
            fun canPublish(revision: Long?): Boolean =
                request == requestSerial && repository.isCatalogueCurrent(revision ?: startedRevision)

            try {
                val completion = repository.searchProgressively(providerId, snapshot.query, snapshot.scope) { strong ->
                    if (canPublish(strong.catalogueRevision)) {
                        mutableState.value = mutableState.value.copy(
                            loading = true,
                            results = strong.results,
                            status = if (strong.results.isEmpty) SearchStatus.Searching else SearchStatus.Results,
                        )
                    }
                }
                if (canPublish(completion.catalogueRevision)) {
                    val results = completion.results
                    mutableState.value = mutableState.value.copy(
                        loading = false,
                        results = results,
                        status = if (results.isEmpty) SearchStatus.NoResults else SearchStatus.Results,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: CatalogueChanged) {
                // A catalogue event schedules a replacement request.
            } catch (_: Exception) {
                if (canPublish(null)) {
                    mutableState.value = mutableState.value.copy(
                        loading = false,
                        status = SearchStatus.Error,
                        errorMessage = "Search is temporarily unavailable.",
                    )
                }
            }
        }
    }

    fun selectRecent(query: String) = setQuery(query)

    fun recordCurrentQuery() {
        val snapshot = mutableState.value
        val providerId = snapshot.activeProviderId ?: return
        if (snapshot.query.isBlank()) return
        viewModelScope.launch {
            repository.recordQuery(providerId, snapshot.query)
            val recents = repository.recentQueries(providerId)
            if (mutableState.value.activeProviderId == providerId) mutableState.value = mutableState.value.copy(recentQueries = recents)
        }
    }

    fun removeRecent(query: String) {
        val providerId = mutableState.value.activeProviderId ?: return
        viewModelScope.launch {
            repository.removeRecent(providerId, query)
            val recents = repository.recentQueries(providerId)
            if (mutableState.value.activeProviderId == providerId) mutableState.value = mutableState.value.copy(recentQueries = recents)
        }
    }

    fun clearRecents() {
        val providerId = mutableState.value.activeProviderId ?: return
        viewModelScope.launch {
            repository.clearRecents(providerId)
            mutableState.value = mutableState.value.copy(recentQueries = emptyList())
        }
    }
}

data class MyListUiState(
    val loading: Boolean = true,
    val data: MyListData = MyListData(),
)

class MyListViewModel(
    private val repository: MyListRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(MyListUiState())
    val state: StateFlow<MyListUiState> = mutableState.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            mutableState.value = MyListUiState(loading = true)
            mutableState.value = MyListUiState(loading = false, data = repository.load())
        }
    }

    fun removeFavorite(item: LibraryFavoriteItem) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(data = repository.removeFavorite(item))
        }
    }
}
