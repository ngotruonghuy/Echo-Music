package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CountryCodeToName
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.ShimmerHost
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.SecureSecrets
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.NewReleaseViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewReleaseScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: NewReleaseViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

  val newReleaseAlbums by viewModel.newReleaseAlbums.collectAsState()
  val newReleaseSongPlaylists by viewModel.newReleaseSongPlaylists.collectAsState()
  val newReleaseSongs by viewModel.newReleaseSongs.collectAsState()
  val newReleaseVideos by viewModel.newReleaseVideos.collectAsState()
  val isLoadingSongs by viewModel.isLoadingSongs.collectAsState()
  val isLoadingVideos by viewModel.isLoadingVideos.collectAsState()
  val selectedCountry by viewModel.selectedCountry.collectAsState()
  var showCountryPicker by rememberSaveable { mutableStateOf(false) }
  // 0 = Albums, 1 = Songs, 2 = Videos
  var mode by rememberSaveable { mutableStateOf(0) }
  val countryName = CountryCodeToName[selectedCountry] ?: selectedCountry.orEmpty()

  // Guest note: new releases follow Content Country via the request locale (visitorData is
  // dropped for those requests, see browseResponse); pull to refresh after changing it.
  val (rawCookie, _) = rememberPreference(InnerTubeCookieKey, "")
  val isGuest = SecureSecrets.decode(rawCookie).isNullOrBlank()

  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  var isRefreshing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
  val pullRefreshState = rememberPullToRefreshState()

  PullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = {
      isRefreshing = true
      viewModel.refresh()
      isRefreshing = false
    },
    state = pullRefreshState,
    modifier = Modifier.fillMaxSize(),
  ) {
  LazyVerticalGrid(
    columns =
      GridCells.Adaptive(
        minSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp,
      ),
    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
  ) {
    item(key = "country_selector", span = { GridItemSpan(maxLineSpan) }) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        AssistChip(
          onClick = { showCountryPicker = true },
          label = { Text(countryName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          trailingIcon = {
            Icon(
              painter = painterResource(R.drawable.expand_more),
              contentDescription = stringResource(R.string.charts_country),
              modifier = Modifier.size(18.dp),
            )
          },
        )
        AssistChip(
          onClick = {
            viewModel.syncChartsCountry { navController.navigate("charts_screen") }
          },
          label = { Text(stringResource(R.string.charts)) },
          trailingIcon = {
            Icon(
              painter = painterResource(R.drawable.trending_up),
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
        )
      }
    }
    item(key = "mode_selector", span = { GridItemSpan(maxLineSpan) }) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      ) {
        FilterChip(
          selected = mode == 0,
          onClick = { mode = 0 },
          label = { Text(stringResource(R.string.albums)) },
        )
        FilterChip(
          selected = mode == 1,
          onClick = { mode = 1 },
          label = { Text(stringResource(R.string.songs)) },
        )
        FilterChip(
          selected = mode == 2,
          onClick = { mode = 2 },
          label = { Text(stringResource(R.string.videos)) },
        )
      }
    }
    if (mode != 0) {
      item(key = "country_note", span = { GridItemSpan(maxLineSpan) }) {
        Text(
          text =
            stringResource(
              if (mode == 1) R.string.new_release_songs_country_note
              else R.string.new_release_videos_country_note,
              countryName,
            ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
    if (isGuest) {
      item(key = "guest_country_note", span = { GridItemSpan(maxLineSpan) }) {
        Text(
          text = stringResource(R.string.new_releases_country_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }
    if (mode == 0) {
      items(
        items = newReleaseAlbums.distinctBy { it.id },
        key = { it.id },
      ) { album ->
        YouTubeGridItem(
          item = album,
          isActive = mediaMetadata?.album?.id == album.id,
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
              onClick = { navController.navigate("album/${album.id}") },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  YouTubeAlbumMenu(
                    albumItem = album,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ),
        )
      }

      if (newReleaseAlbums.isEmpty()) {
        items(8) { ShimmerHost { GridItemPlaceHolder(fillMaxWidth = true) } }
      }
    } else if (mode == 1 && newReleaseSongPlaylists.isNotEmpty()) {
      items(
        items = newReleaseSongPlaylists.distinctBy { it.id },
        key = { "playlist_${it.id}" },
      ) { playlist ->
        YouTubeGridItem(
          item = playlist,
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
              onClick = { navController.navigate("online_playlist/${playlist.id}") },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  YouTubePlaylistMenu(
                    playlist = playlist,
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ),
        )
      }
    } else {
      val list = if (mode == 1) newReleaseSongs else newReleaseVideos
      val isLoading = if (mode == 1) isLoadingSongs else isLoadingVideos
      list.distinctBy { it.id }.forEach { song ->
        item(key = "song_${song.id}", span = { GridItemSpan(maxLineSpan) }) {
          YouTubeListItem(
            item = song,
            isActive = song.id == mediaMetadata?.id,
            isPlaying = isPlaying,
            isSwipeable = false,
            color = Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            trailingContent = {
              IconButton(
                onClick = {
                  menuState.show {
                    YouTubeSongMenu(
                      song = song,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
                onLongClick = {},
              ) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = null,
                )
              }
            },
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    if (song.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        YouTubeQueue.radio(song.toMediaMetadata()),
                      )
                    }
                  },
                  onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuState.show {
                      YouTubeSongMenu(
                        song = song,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  },
                ),
          )
        }
      }

      if (isLoading) {
        item(key = "songs_loading", span = { GridItemSpan(maxLineSpan) }) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }

      if (list.isEmpty() && !isLoading) {
        item(key = "songs_empty", span = { GridItemSpan(maxLineSpan) }) {
          Text(
            text =
              stringResource(
                if (mode == 1) R.string.no_new_release_songs
                else R.string.no_new_release_videos,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
          )
        }
      }

    }
  }
  }

  TopAppBar(
    title = { Text(stringResource(R.string.new_release_albums)) },
    navigationIcon = {
      IconButton(
        onClick = navController::navigateUp,
        onLongClick = navController::backToMain,
      ) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = null,
        )
      }
    },
  )

  if (showCountryPicker) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val countries =
      remember {
        CountryCodeToName.entries.map { it.key to it.value }.sortedBy { it.second }
      }
    ModalBottomSheet(onDismissRequest = { showCountryPicker = false }, sheetState = sheetState) {
      Text(
        text = stringResource(R.string.content_country),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
      )
      LazyColumn(modifier = Modifier.fillMaxWidth()) {
        lazyItems(items = countries, key = { it.first }) { (code, name) ->
          val selected = code == selectedCountry
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  showCountryPicker = false
                  viewModel.selectCountry(code)
                }
                .padding(horizontal = 24.dp, vertical = 14.dp),
          ) {
            Text(
              text = name,
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            if (selected) {
              Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}
