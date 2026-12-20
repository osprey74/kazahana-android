package com.kazahana.app.ui.timeline

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.annotation.StringRes
import androidx.navigation.toRoute
import com.kazahana.app.R
import com.kazahana.app.data.model.PostView
import com.kazahana.app.data.repository.PostRepository
import com.kazahana.app.ui.navigation.QuotesListRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * `sort` of app.bsky.feed.getQuotes — the official client's Top / Latest tabs.
 * [TOP] ranks by like count, [LATEST] by recency.
 */
enum class QuotesSort(val value: String, @StringRes val labelRes: Int) {
    TOP("top", R.string.post_quotes_sort_top),
    LATEST("latest", R.string.post_quotes_sort_latest),
}

data class QuotesListUiState(
    val posts: List<PostView> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val error: String? = null,
    val cursor: String? = null,
    val sort: QuotesSort = QuotesSort.TOP,
)

@HiltViewModel
class QuotesListViewModel @Inject constructor(
    private val postRepository: PostRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val postUri: String = savedStateHandle.toRoute<QuotesListRoute>().postUri

    private val _uiState = MutableStateFlow(QuotesListUiState())
    val uiState: StateFlow<QuotesListUiState> = _uiState.asStateFlow()

    init {
        loadQuotes()
    }

    fun selectSort(sort: QuotesSort) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort, posts = emptyList(), cursor = null, hasMore = true) }
        loadQuotes()
    }

    private fun loadQuotes() {
        val sort = _uiState.value.sort
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            postRepository.getQuotes(postUri, sort = sort.value)
                .onSuccess { response ->
                    // Ignore a response that arrived after the tab changed.
                    if (_uiState.value.sort != sort) return@onSuccess
                    _uiState.update {
                        it.copy(
                            posts = response.posts.distinctBy { post -> post.uri },
                            isLoading = false,
                            cursor = response.cursor,
                            hasMore = response.cursor != null,
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, error = e.message)
                    }
                }
        }
    }

    fun loadMore() {
        val currentCursor = _uiState.value.cursor ?: return
        if (_uiState.value.isLoadingMore) return
        val sort = _uiState.value.sort

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            postRepository.getQuotes(postUri, cursor = currentCursor, sort = sort.value)
                .onSuccess { response ->
                    if (_uiState.value.sort != sort) return@onSuccess
                    _uiState.update { state ->
                        // A rebuilt "top" ranking can repeat a post across pages;
                        // keep the first occurrence.
                        val seen = state.posts.mapTo(mutableSetOf()) { post -> post.uri }
                        val added = response.posts.filter { post -> seen.add(post.uri) }
                        state.copy(
                            posts = state.posts + added,
                            isLoadingMore = false,
                            cursor = response.cursor,
                            hasMore = response.cursor != null,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingMore = false) }
                }
        }
    }
}
