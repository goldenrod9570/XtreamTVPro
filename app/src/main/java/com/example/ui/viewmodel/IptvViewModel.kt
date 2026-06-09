package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.FavoriteChannel
import com.example.data.model.Playlist
import com.example.data.model.XtreamCategory
import com.example.data.model.XtreamStream
import com.example.data.repository.IptvRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class IptvViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = IptvRepository(database.iptvDao())

    // Theme (null = system, true = dark, false = light)
    private val _isDarkTheme = MutableStateFlow<Boolean?>(null)
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    fun setTheme(dark: Boolean?) {
        _isDarkTheme.value = dark
    }

    // Playlists
    val playlists: StateFlow<List<Playlist>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active playlist
    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    // Screen State
    private val _navState = MutableStateFlow<Screen>(Screen.PlaylistSelector)
    val navState: StateFlow<Screen> = _navState.asStateFlow()

    // Loading & Errors
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Channels Data
    private val _categories = MutableStateFlow<List<XtreamCategory>>(emptyList())
    val categories: StateFlow<List<XtreamCategory>> = _categories.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String>("all")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _allStreams = MutableStateFlow<List<XtreamStream>>(emptyList())
    val allStreams: StateFlow<List<XtreamStream>> = _allStreams.asStateFlow()

    private val _selectedType = MutableStateFlow<String>("live") // "live", "movie", "series"
    val selectedType: StateFlow<String> = _selectedType.asStateFlow()

    // Favorites for current playlist
    val favorites: StateFlow<List<FavoriteChannel>> = _selectedPlaylist
        .flatMapLatest { playlist ->
            if (playlist != null) {
                repository.getFavorites(playlist.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Hot stream playing
    private val _activeStream = MutableStateFlow<XtreamStream?>(null)
    val activeStream: StateFlow<XtreamStream?> = _activeStream.asStateFlow()

    // Active stream backstack for channel navigation (zapping)
    private val _playbackQueue = MutableStateFlow<List<XtreamStream>>(emptyList())
    val playbackQueue: StateFlow<List<XtreamStream>> = _playbackQueue.asStateFlow()

    // Search Query
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Sound Booster levels: 0 to 200 (100 is normal, max 200 is augmented amplifier DB)
    private val _boosterLevel = MutableStateFlow(100)
    val boosterLevel: StateFlow<Int> = _boosterLevel.asStateFlow()

    fun setBoosterLevel(level: Int) {
        _boosterLevel.value = level.coerceIn(0, 200)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setType(type: String) {
        _selectedType.value = type
        _selectedCategory.value = "all"
        _searchQuery.value = ""
        loadCategoriesAndStreams()
    }

    fun setCategory(categoryId: String) {
        _selectedCategory.value = categoryId
        loadStreamsForSelectedCategory()
    }

    fun selectPlaylist(playlistId: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val playlist = repository.getPlaylist(playlistId)
                if (playlist != null) {
                    _selectedPlaylist.value = playlist
                    _selectedType.value = "live"
                    _selectedCategory.value = "all"
                    _searchQuery.value = ""
                    _navState.value = Screen.Home
                    loadCategoriesAndStreams()
                } else {
                    _errorMessage.value = "Oynatma listesi yüklenemedi."
                }
            } catch (e: Exception) {
                _errorMessage.value = "Hata oluştu: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun playStream(stream: XtreamStream?) {
        _activeStream.value = stream
        if (stream != null) {
            // Populate playback queue for channel zapping (fast switching)
            _playbackQueue.value = _allStreams.value.filter { it.categoryId == _selectedCategory.value || _selectedCategory.value == "all" }
            _navState.value = Screen.Player
        }
    }

    fun zapNext() {
        val current = _activeStream.value ?: return
        val list = _playbackQueue.value
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.streamId == current.streamId }
        if (index != -1 && index < list.size - 1) {
            playStream(list[index + 1])
        } else if (index == list.size - 1) {
            playStream(list[0]) // loop
        }
    }

    fun zapPrevious() {
        val current = _activeStream.value ?: return
        val list = _playbackQueue.value
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.streamId == current.streamId }
        if (index > 0) {
            playStream(list[index - 1])
        } else if (index == 0) {
            playStream(list[list.size - 1]) // loop
        }
    }

    fun getStreamUrl(stream: XtreamStream): String {
        val playlist = _selectedPlaylist.value ?: return ""
        return repository.buildStreamUrl(playlist, stream.streamId ?: "", _selectedType.value, stream.containerExtension)
    }

    // Favorites Action
    fun toggleFavorite(stream: XtreamStream) {
        val playlist = _selectedPlaylist.value ?: return
        val streamId = stream.streamId ?: return
        val favId = "${playlist.id}_${streamId}_${_selectedType.value}"
        viewModelScope.launch(Dispatchers.IO) {
            if (repository.isFavorite(favId)) {
                repository.removeFavorite(favId)
            } else {
                val url = repository.buildStreamUrl(playlist, streamId, _selectedType.value, stream.containerExtension)
                repository.addFavorite(
                    FavoriteChannel(
                        id = favId,
                        playlistId = playlist.id,
                        streamId = streamId,
                        name = stream.name,
                        type = _selectedType.value,
                        categoryId = stream.categoryId ?: "unknown",
                        streamUrl = url,
                        iconUrl = stream.streamIcon
                    )
                )
            }
        }
    }

    fun loadCategoriesAndStreams() {
        val playlist = _selectedPlaylist.value ?: return
        val type = _selectedType.value
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val cats = repository.getCategories(playlist, type)
                _categories.value = if (cats.none { it.categoryId == "all" }) {
                    listOf(XtreamCategory("all", "Tüm Kategoriler")) + cats
                } else {
                    cats
                }
                
                val streams = repository.getStreams(playlist, type, _selectedCategory.value)
                _allStreams.value = streams
            } catch (e: Exception) {
                _errorMessage.value = "Kategoriler yüklenirken hata oluştu."
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun loadStreamsForSelectedCategory() {
        val playlist = _selectedPlaylist.value ?: return
        val type = _selectedType.value
        val categoryId = _selectedCategory.value
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val streams = repository.getStreams(playlist, type, categoryId)
                _allStreams.value = streams
            } catch (e: Exception) {
                _errorMessage.value = "Kanallar filtrelenirken hata oluştu."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun navigateTo(screen: Screen) {
        _navState.value = screen
    }

    fun testAndAddPlaylist(name: String, serverUrl: String, username: String, password: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            
            // Clean paths if they contain standard URL schemes
            var cleanUrl = serverUrl.trim()
            if (cleanUrl.startsWith("https://")) cleanUrl = cleanUrl.substring(8)
            if (cleanUrl.startsWith("http://")) cleanUrl = cleanUrl.substring(7)
            if (cleanUrl.endsWith("/")) cleanUrl = cleanUrl.dropLast(1)

            val success = repository.testConnection(cleanUrl, username.trim(), password.trim())
            if (success) {
                val localPlaylist = Playlist(
                    name = name.ifEmpty { "Yeni IPTV Aboneliği" },
                    serverUrl = cleanUrl,
                    username = username.trim(),
                    password = password.trim()
                )
                repository.addPlaylist(localPlaylist)
                onComplete(true)
            } else {
                _errorMessage.value = "Kimlik doğrulaması başarısız oldu. Lütfen IPTV bilgilerinizi kontrol edin."
                onComplete(false)
            }
            _isLoading.value = false
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylist.value?.id == playlistId) {
                _selectedPlaylist.value = null
                _navState.value = Screen.PlaylistSelector
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}

sealed interface Screen {
    object PlaylistSelector : Screen
    object AddPlaylist : Screen
    object Home : Screen
    object Player : Screen
}
