package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.edit
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.filterExplicit
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.ChartsCountryKey
import echo.music.iad1tya.constants.ContentCountryKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.NewReleaseCountryKey
import echo.music.iad1tya.constants.SYSTEM_DEFAULT
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val SINGLE_BATCH_SIZE = 12

@HiltViewModel
class NewReleaseViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  private val database: MusicDatabase,
) : ViewModel() {
  private val _newReleaseAlbums = MutableStateFlow<List<AlbumItem>>(emptyList())
  val newReleaseAlbums = _newReleaseAlbums.asStateFlow()

  /** ISO code of the country shown, chosen by the user or defaulting to Content Country. */
  private val _selectedCountry = MutableStateFlow<String?>(null)
  val selectedCountry = _selectedCountry.asStateFlow()

  /** Tracks from the country's Single releases, loaded in batches when Songs is opened. */
  private val _newReleaseSongs = MutableStateFlow<List<SongItem>>(emptyList())
  val newReleaseSongs = _newReleaseSongs.asStateFlow()

  private val _isLoadingSongs = MutableStateFlow(false)
  val isLoadingSongs = _isLoadingSongs.asStateFlow()

  private val _canLoadMoreSongs = MutableStateFlow(false)
  val canLoadMoreSongs = _canLoadMoreSongs.asStateFlow()

  private var songsLoadedCount = 0
  private var songsGeneration = 0
  private var songsJob: Job? = null
  private var loadJob: Job? = null
  private var loadGeneration = 0

  private fun contentCountry(): String? =
    context.dataStore
      .get(ContentCountryKey)
      ?.takeIf { it.isNotBlank() && it != SYSTEM_DEFAULT }

  private fun defaultCountry(): String =
    context.dataStore
      .get(NewReleaseCountryKey)
      ?.takeIf { it.isNotBlank() }
      ?: contentCountry()
      ?: YouTube.locale.gl.uppercase()

  private fun resetSongs() {
    songsJob?.cancel()
    songsGeneration++
    songsLoadedCount = 0
    _newReleaseSongs.value = emptyList()
    _isLoadingSongs.value = false
    _canLoadMoreSongs.value = false
  }

  private fun reload() {
    loadJob?.cancel()
    val generation = ++loadGeneration
    loadJob =
      viewModelScope.launch {
        resetSongs()
        val country = _selectedCountry.value ?: defaultCountry().also { _selectedCountry.value = it }
        val result = YouTube.newReleaseAlbums(country = country)
        val hiddenExplicit = context.dataStore.get(HideExplicitKey, false)
        val videos = YouTube.newReleaseVideos(country = country).getOrNull()
        if (generation != loadGeneration) return@launch
        if (videos != null) {
          _newReleaseSongs.value =
            if (hiddenExplicit) videos.filterNot { it.explicit } else videos
        }
        result
          .onSuccess { albums ->
            val artists: MutableMap<Int, String> = mutableMapOf()
            val favouriteArtists: MutableMap<Int, String> = mutableMapOf()
            database.allArtistsByPlayTime().first().let { list ->
              var favIndex = 0
              for ((artistsIndex, artist) in list.withIndex()) {
                artists[artistsIndex] = artist.id
                if (artist.artist.bookmarkedAt != null) {
                  favouriteArtists[favIndex] = artist.id
                  favIndex++
                }
              }
            }
            if (generation != loadGeneration) return@launch
            val filteredAlbums =
              albums
                .sortedBy { album ->
                  val artistIds = album.artists.orEmpty().mapNotNull { it.id }
                  val firstArtistKey =
                    artistIds.firstNotNullOfOrNull { artistId ->
                      if (artistId in favouriteArtists.values) {
                        favouriteArtists.entries.firstOrNull { it.value == artistId }?.key
                      } else {
                        artists.entries.firstOrNull { it.value == artistId }?.key
                      }
                    } ?: Int.MAX_VALUE
                  firstArtistKey
                }
                .filterExplicit(hiddenExplicit)
            _newReleaseAlbums.value = filteredAlbums
            _canLoadMoreSongs.value = filteredAlbums.any { isSingle(it) }
          }
          .onFailure { reportException(it) }
      }
  }

  private fun isSingle(album: AlbumItem): Boolean =
    album.releaseType.equals("Single", ignoreCase = true)

  /** Loads the next batch of tracks from Single releases, for the Songs view. */
  fun loadMoreSongs() {
    if (_isLoadingSongs.value) return
    val singles = _newReleaseAlbums.value.filter(::isSingle)
    val batch = singles.drop(songsLoadedCount).take(SINGLE_BATCH_SIZE)
    if (batch.isEmpty()) {
      _canLoadMoreSongs.value = false
      return
    }
    songsLoadedCount += batch.size
    _canLoadMoreSongs.value = songsLoadedCount < singles.size
    _isLoadingSongs.value = true
    val generation = songsGeneration
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    songsJob =
      viewModelScope.launch {
        try {
          val semaphore = Semaphore(4)
          val tracks =
            coroutineScope {
              batch
                .map { single ->
                  async {
                    semaphore.withPermit {
                      YouTube.playlist(single.playlistId)
                        .getOrNull()
                        ?.songs
                        .orEmpty()
                        .let { songs -> if (hideExplicit) songs.filterNot { it.explicit } else songs }
                    }
                  }
                }
                .awaitAll()
                .flatten()
            }
          if (generation != songsGeneration) return@launch
          _newReleaseSongs.value =
            (_newReleaseSongs.value + tracks).distinctBy { it.id }
        } finally {
          if (generation == songsGeneration) _isLoadingSongs.value = false
        }
      }
  }

  init {
    reload()
  }

  /** Loads New Releases for another country and remembers the choice. */
  fun selectCountry(code: String) {
    if (code != _selectedCountry.value) {
      _selectedCountry.value = code
      _newReleaseAlbums.value = emptyList()
      viewModelScope.launch {
        context.dataStore.edit { it[NewReleaseCountryKey] = code }
      }
    }
    reload()
  }

  /** Lets the Charts screen show the same country as the one picked here. */
  fun syncChartsCountry(onDone: () -> Unit) {
    val code = _selectedCountry.value
    if (code == null) {
      onDone()
      return
    }
    viewModelScope.launch {
      context.dataStore.edit { it[ChartsCountryKey] = code }
      onDone()
    }
  }

  /** Reloads New Releases for the selected country (call on pull-to-refresh). */
  fun refresh() {
    _newReleaseAlbums.value = emptyList()
    reload()
  }
}
