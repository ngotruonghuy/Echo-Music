package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.edit
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.PlaylistItem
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
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

  /** Country "New & Trending Songs" playlists from YouTube's Music page (youtube.com/music). */
  private val _newReleaseSongPlaylists = MutableStateFlow<List<PlaylistItem>>(emptyList())
  val newReleaseSongPlaylists = _newReleaseSongPlaylists.asStateFlow()

  /**
   * Country chart songs, shown as a flat list when YouTube has no "New & Trending Songs" shelf for
   * the picked country.
   */
  private val _newReleaseSongs = MutableStateFlow<List<SongItem>>(emptyList())
  val newReleaseSongs = _newReleaseSongs.asStateFlow()

  /** Country music videos from the "New Music Videos" shelf on YouTube's Music page. */
  private val _newReleaseVideos = MutableStateFlow<List<SongItem>>(emptyList())
  val newReleaseVideos = _newReleaseVideos.asStateFlow()

  private val _isLoadingSongs = MutableStateFlow(false)
  val isLoadingSongs = _isLoadingSongs.asStateFlow()

  private val _isLoadingVideos = MutableStateFlow(false)
  val isLoadingVideos = _isLoadingVideos.asStateFlow()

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

  private fun reload() {
    loadJob?.cancel()
    val generation = ++loadGeneration
    loadJob =
      viewModelScope.launch {
        _newReleaseSongPlaylists.value = emptyList()
        _newReleaseSongs.value = emptyList()
        _newReleaseVideos.value = emptyList()
        _isLoadingSongs.value = true
        _isLoadingVideos.value = true
        val country = _selectedCountry.value ?: defaultCountry().also { _selectedCountry.value = it }
        val hiddenExplicit = context.dataStore.get(HideExplicitKey, false)
        val explicitFiltered: (List<SongItem>) -> List<SongItem> = { list ->
          if (hiddenExplicit) list.filterNot { it.explicit } else list
        }

        val playlistsDeferred = async {
          YouTube.newReleaseSongPlaylists(country = country).getOrNull().orEmpty()
        }
        val albumsDeferred = async {
          // Albums are derived from the song playlists; reuse the shelf fetched above.
          playlistsDeferred.await()
          val albums = YouTube.newReleaseAlbums(country = country).getOrNull().orEmpty()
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
        }
        val videosDeferred = async {
          YouTube.newReleaseVideos(country = country)
            .getOrNull()
            .orEmpty()
            .distinctBy { it.id }
            .let(explicitFiltered)
        }

        // Songs tab: the country's playlists when YouTube has that shelf, otherwise the country's
        // chart songs ("Trending 20 <Country>", whose audio playlists start with "OLAK5uy_") as a
        // flat list.
        val playlists = playlistsDeferred.await()
        if (generation != loadGeneration) return@launch
        _newReleaseSongPlaylists.value = playlists
        val songs =
          if (playlists.isNotEmpty()) {
            emptyList()
          } else {
            val songPlaylists =
              YouTube.getChartsPage(country = country)
                .getOrNull()
                ?.sections
                .orEmpty()
                .flatMap { it.items }
                .filterIsInstance<PlaylistItem>()
                .filter { it.id.startsWith("OLAK5uy_") }
                .distinctBy { it.id }
            songPlaylists
              .flatMap { playlist -> YouTube.playlist(playlist.id).getOrNull()?.songs.orEmpty() }
              .distinctBy { it.id }
              .let(explicitFiltered)
          }
        if (generation != loadGeneration) return@launch
        _newReleaseSongs.value = songs
        _isLoadingSongs.value = false

        val albums = albumsDeferred.await()
        if (generation != loadGeneration) return@launch
        _newReleaseAlbums.value = albums

        val videos = videosDeferred.await()
        if (generation != loadGeneration) return@launch
        _newReleaseVideos.value = videos
        _isLoadingVideos.value = false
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
