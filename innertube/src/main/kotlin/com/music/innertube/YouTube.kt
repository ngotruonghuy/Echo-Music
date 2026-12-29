package com.music.innertube

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.AccountInfo
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.GridRenderer
import com.music.innertube.models.MediaInfo
import com.music.innertube.models.MusicCarouselShelfRenderer
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.MusicShelfRenderer
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.Run
import com.music.innertube.models.SearchSuggestions
import com.music.innertube.models.SectionListRenderer
import com.music.innertube.models.SongItem
import com.music.innertube.models.TasteSignals
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import com.music.innertube.models.YTItem
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.YouTubeClient.Companion.WEB
import com.music.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.models.body.BrowseBody
import com.music.innertube.models.comment.CommentResponse
import com.music.innertube.models.comment.CommentThreadRenderer
import com.music.innertube.models.extractCountText
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.getContinuation
import com.music.innertube.models.getItems
import com.music.innertube.models.oddElements
import com.music.innertube.models.response.AccountMenuResponse
import com.music.innertube.models.response.BrowseResponse
import com.music.innertube.models.response.CreatePlaylistResponse
import com.music.innertube.models.response.EditPlaylistResponse
import com.music.innertube.models.response.FeedbackResponse
import com.music.innertube.models.response.GetQueueResponse
import com.music.innertube.models.response.GetSearchSuggestionsResponse
import com.music.innertube.models.response.GetTranscriptResponse
import com.music.innertube.models.response.ImageUploadResponse
import com.music.innertube.models.response.NextResponse
import com.music.innertube.models.response.PlayerResponse
import com.music.innertube.models.response.SearchResponse
import com.music.innertube.pages.AlbumPage
import com.music.innertube.pages.ArtistItemsContinuationPage
import com.music.innertube.pages.ArtistItemsPage
import com.music.innertube.pages.ArtistPage
import com.music.innertube.pages.BrowseResult
import com.music.innertube.pages.ChartsPage
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.HistoryPage
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.LibraryContinuationPage
import com.music.innertube.pages.LibraryPage
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.pages.NewReleaseAlbumPage
import com.music.innertube.pages.NextPage
import com.music.innertube.pages.NextResult
import com.music.innertube.pages.PlaylistContinuationPage
import com.music.innertube.pages.PlaylistPage
import com.music.innertube.pages.PodcastPage
import com.music.innertube.pages.RelatedPage
import com.music.innertube.pages.SearchPage
import com.music.innertube.pages.SearchRanking
import com.music.innertube.pages.SearchResult
import com.music.innertube.pages.SearchSuggestionPage
import com.music.innertube.pages.SearchSummary
import com.music.innertube.pages.SearchSummaryPage
import com.music.innertube.utils.parseTime
import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText
import java.net.Proxy
import kotlin.random.Random
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parse useful data with [InnerTube] sending requests. Modified from
 * [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
object YouTube {
  var blockedArtists: Set<String> = emptySet()
  var dislikedSongs: Set<String> = emptySet()
  private val innerTube = InnerTube()

  var locale: YouTubeLocale
    get() = innerTube.locale
    set(value) {
      innerTube.locale = value
    }

  var visitorData: String?
    get() = innerTube.visitorData
    set(value) {
      innerTube.visitorData = value
    }

  var dataSyncId: String?
    get() = innerTube.dataSyncId
    set(value) {
      innerTube.dataSyncId = value
    }

  var cookie: String?
    get() = innerTube.cookie
    set(value) {
      innerTube.cookie = value
    }

  var proxy: Proxy?
    get() = innerTube.proxy
    set(value) {
      innerTube.proxy = value
    }

  var proxyAuth: String?
    get() = innerTube.proxyAuth
    set(value) {
      innerTube.proxyAuth = value
    }

  var useLoginForBrowse: Boolean
    get() = innerTube.useLoginForBrowse
    set(value) {
      innerTube.useLoginForBrowse = value
    }

  var ipVersion: com.music.innertube.models.IpVersion
    get() = innerTube.ipVersion
    set(value) {
      innerTube.ipVersion = value
    }

  suspend fun refreshVisitorData(): Result<String> = visitorData().onSuccess { visitorData = it }

  fun clearGuestSession() {
    visitorData = null
    dataSyncId = null
  }

  suspend fun searchSuggestions(query: String): Result<SearchSuggestions> = runCatching {
    val response =
      innerTube.getSearchSuggestions(WEB_REMIX, query).body<GetSearchSuggestionsResponse>()
    SearchSuggestions(
      queries =
        response.contents
          ?.getOrNull(0)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull { content ->
            content.searchSuggestionRenderer?.suggestion?.runs?.joinToString(separator = "") {
              it.text
            }
          }
          .orEmpty(),
      recommendedItems =
        response.contents
          ?.getOrNull(1)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull {
            it.musicResponsiveListItemRenderer?.let { renderer ->
              SearchSuggestionPage.fromMusicResponsiveListItemRenderer(renderer)
            }
          }
          .orEmpty()
          .filterBlockedArtists()
          .filterDislikedSongs(),
    )
  }

  suspend fun searchSummary(query: String): Result<SearchSummaryPage> = runCatching {
    val response = innerTube.search(WEB_REMIX, query).body<SearchResponse>()
    val contents =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        .orEmpty()

    // The card on top is not a section of its own: what it holds leads the ranked list.
    val cardItems =
      contents
        .mapNotNull { it.musicCardShelfRenderer }
        .flatMap { card ->
          listOfNotNull(SearchSummaryPage.fromMusicCardShelfRenderer(card)) +
            card.contents
              ?.mapNotNull { it.musicResponsiveListItemRenderer }
              ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
              .orEmpty()
        }

    val shelfSummaries = contents.mapNotNull { content ->
      val shelf = content.musicShelfRenderer ?: return@mapNotNull null
      SearchSummary(
        title = shelf.title?.runs?.firstOrNull()?.text ?: YouTubeConstants.DEFAULT_OTHER_RESULTS,
        items =
          shelf.contents
            ?.getItems()
            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
            ?.distinctBy { it.id }
            ?.ifEmpty { null } ?: return@mapNotNull null,
      )
    }

    val flatItems =
      contents
        .mapNotNull { it.itemSectionRenderer }
        .flatMap { it.contents.orEmpty() }
        .mapNotNull { it.musicResponsiveListItemRenderer }
        .mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }

    val inOrder = (cardItems + shelfSummaries.flatMap { it.items } + flatItems).distinctBy { it.id }
    val ranked = SearchRanking.bestFirst(query, tracksBeforeVideos(inOrder))

    // By kind, the kind the search is about first: looking for a playlist, its section is not the
    // last one. A shelf YouTube gives no name is not a section either.
    val namedShelves = shelfSummaries.filter { it.title != YouTubeConstants.DEFAULT_OTHER_RESULTS }
    val shelved = namedShelves.flatMap { it.items }.map { it.id }.toSet()
    val byKind =
      ranked
        .filter { it.id !in shelved }
        .groupBy { item ->
          when (item) {
            is SongItem ->
              if (item.isPodcastEpisode) "Episodes" else if (item.isVideoSong) "Videos" else "Songs"
            is AlbumItem -> "Albums"
            is ArtistItem -> "Artists"
            is PlaylistItem -> "Playlists"
          }
        }
        .map { (title, items) -> SearchSummary(title = title, items = items) }

    SearchSummaryPage(summaries = namedShelves + byKind, ranked = ranked)
      .filterBlockedArtists()
      .filterDislikedSongs()
  }

  /** The album track of the same song as [video] and by the same artist, if there is one. */
  private fun trackOf(video: SongItem, items: List<YTItem>): SongItem? {
    val title = comparableText(video.title)
    val artists = video.artists.map { comparableText(it.name) }.toSet()
    return items.filterIsInstance<SongItem>().firstOrNull { track ->
      !track.isVideoSong &&
        comparableText(track.title) == title &&
        track.artists.any { comparableText(it.name) in artists }
    }
  }

  private fun comparableText(text: String): String = SearchRanking.comparable(text)

  /** YouTube often ranks a song's video first: its album track, when there is one, comes first. */
  private fun tracksBeforeVideos(items: List<YTItem>): List<YTItem> {
    val ordered = items.toMutableList()
    var index = 0
    while (index < ordered.size) {
      val item = ordered[index]
      if (item is SongItem && item.isVideoSong && !item.isPodcastEpisode) {
        val track = trackOf(item, ordered.drop(index + 1))
        if (track != null) {
          ordered.remove(track)
          ordered.add(index, track)
          index++
        }
      }
      index++
    }
    return ordered
  }

  suspend fun search(
    query: String,
    filter: SearchFilter,
    setLogin: Boolean? = null,
  ): Result<SearchResult> = runCatching {
    val response =
      innerTube.search(WEB_REMIX, query, filter.value, setLogin = setLogin).body<SearchResponse>()
    val musicShelfRenderer =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.mapNotNull { it.musicShelfRenderer }
        ?.firstOrNull()
    SearchResult(
      items =
        musicShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull { SearchPage.toYTItem(it) }
          .orEmpty()
          .filterBlockedArtists()
          .filterDislikedSongs(),
      continuation = musicShelfRenderer?.continuations?.getContinuation(),
    )
  }

  suspend fun searchContinuation(continuation: String): Result<SearchResult> = runCatching {
    val response = innerTube.search(WEB_REMIX, continuation = continuation).body<SearchResponse>()
    val items =
      response.continuationContents?.musicShelfContinuation?.contents?.mapNotNull {
        SearchPage.toYTItem(it.musicResponsiveListItemRenderer)
      } ?: emptyList()
    SearchResult(
      items = items.filterBlockedArtists().filterDislikedSongs(),
      continuation =
        if (items.isEmpty()) null
        else
          response.continuationContents?.musicShelfContinuation?.continuations?.getContinuation(),
    )
  }

  suspend fun album(browseId: String, withSongs: Boolean = true): Result<AlbumPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, browseId, setLogin = true).body<BrowseResponse>()

    fun mapRuns(runs: List<Run>?): List<Run>? = runs?.map { run ->
      Run(text = ApiText.clean(run.text), navigationEndpoint = run.navigationEndpoint)
    }

    val descriptionRuns = sequence {
      // Check all tabs in twoColumnBrowseResultsRenderer
      response.contents?.twoColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicDescriptionShelfRenderer?.description?.runs?.let { yield(it) }
        }
      }
      // Check all tabs in singleColumnBrowseResultsRenderer
      response.contents?.singleColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicDescriptionShelfRenderer?.description?.runs?.let { yield(it) }
        }
      }
      // Check headers
      response.header?.musicDetailHeaderRenderer?.description?.runs?.let { yield(it) }
      response.header?.musicImmersiveHeaderRenderer?.description?.runs?.let { yield(it) }
      response.header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicDetailHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }
      response.header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicResponsiveHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }

      // Check musicResponsiveHeaderRenderer in contents
      response.contents?.twoColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicResponsiveHeaderRenderer?.description?.runs?.let { yield(it) }
        }
      }
      response.contents?.singleColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicResponsiveHeaderRenderer?.description?.runs?.let { yield(it) }
        }
      }
    }
      .firstOrNull()
      ?.let(::mapRuns)

    val description = descriptionRuns?.joinToString(separator = "") { it.text }

    if (browseId.contains("FEmusic_library_privately_owned_release_detail")) {
      val playlistId =
        response.header
          ?.musicDetailHeaderRenderer
          ?.menu
          ?.menuRenderer
          ?.topLevelButtons
          ?.firstOrNull()
          ?.buttonRenderer
          ?.navigationEndpoint
          ?.watchPlaylistEndpoint
          ?.playlistId!!
      val albumItem =
        AlbumItem(
          browseId = browseId,
          playlistId = playlistId,
          title =
            response.header.musicDetailHeaderRenderer.title.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)!!,
          artists =
            response.header.musicDetailHeaderRenderer.subtitle.runs
              ?.filter { it.navigationEndpoint != null }
              ?.map {
                Artist(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              },
          year =
            response.header.musicDetailHeaderRenderer.subtitle.runs
              ?.lastOrNull()
              ?.text
              ?.toIntOrNull(),
          thumbnail =
            response.header.musicDetailHeaderRenderer.thumbnail.croppedSquareThumbnailRenderer
              ?.thumbnail
              ?.thumbnails
              ?.lastOrNull()!!
              .url,
          explicit = false, // TODO: Extract explicit badge for albums from YouTube response
          description = description,
        )
      return@runCatching AlbumPage(
        album = albumItem,
        songs =
          response.contents
            ?.singleColumnBrowseResultsRenderer
            ?.tabs
            ?.firstOrNull()
            ?.tabRenderer
            ?.content
            ?.sectionListRenderer
            ?.contents
            ?.firstOrNull()
            ?.musicShelfRenderer
            ?.contents
            ?.getItems()
            ?.mapNotNull { AlbumPage.getSong(it, albumItem) }!!
            .toMutableList(),
        otherVersions = emptyList(),
        description = description,
        descriptionRuns = descriptionRuns,
      )
    } else {
      val playlistId =
        response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')!!
      val albumItem =
        AlbumItem(
          browseId = browseId,
          playlistId = playlistId,
          title =
            response.contents
              ?.twoColumnBrowseResultsRenderer
              ?.tabs
              ?.firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)!!,
          artists =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.straplineTextOne
              ?.runs
              ?.oddElements()
              ?.map {
                Artist(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              }!!,
          year =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.subtitle
              ?.runs
              ?.lastOrNull()
              ?.text
              ?.toIntOrNull(),
          thumbnail =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.thumbnail
              ?.musicThumbnailRenderer
              ?.thumbnail
              ?.thumbnails
              ?.lastOrNull()
              ?.url!!,
          explicit = false, // TODO: Extract explicit badge for albums from YouTube response
          description = description,
        )
      return@runCatching AlbumPage(
        album = albumItem,
        songs = if (withSongs) albumSongs(playlistId, albumItem).getOrThrow() else emptyList(),
        otherVersions =
          response.contents.twoColumnBrowseResultsRenderer.secondaryContents
            ?.sectionListRenderer
            ?.contents
            ?.find {
              it.musicCarouselShelfRenderer
                ?.header
                ?.musicCarouselShelfBasicHeaderRenderer
                ?.title
                ?.runs
                ?.any { it.text.contains("versions", ignoreCase = true) } == true
            }
            ?.musicCarouselShelfRenderer
            ?.contents
            ?.mapNotNull { it.musicTwoRowItemRenderer }
            ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
            .orEmpty(),
        releasesForYou =
          response.contents.twoColumnBrowseResultsRenderer.secondaryContents
            ?.sectionListRenderer
            ?.contents
            ?.find {
              it.musicCarouselShelfRenderer
                ?.header
                ?.musicCarouselShelfBasicHeaderRenderer
                ?.title
                ?.runs
                ?.any {
                  it.text.contains("releases", ignoreCase = true) ||
                    it.text.contains("more from", ignoreCase = true)
                } == true
            }
            ?.musicCarouselShelfRenderer
            ?.contents
            ?.mapNotNull { it.musicTwoRowItemRenderer }
            ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
            .orEmpty(),
        description = description,
        descriptionRuns = descriptionRuns,
      )
    }
  }

  suspend fun albumSongs(playlistId: String, album: AlbumItem? = null): Result<List<SongItem>> =
    runCatching {
      var response = innerTube.browse(WEB_REMIX, "VL$playlistId").body<BrowseResponse>()
      val songs =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.musicPlaylistShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull { AlbumPage.getSong(it, album) }!!
          .toMutableList()
      var continuation =
        response.contents.twoColumnBrowseResultsRenderer.secondaryContents.sectionListRenderer
          .contents
          .firstOrNull()
          ?.musicPlaylistShelfRenderer
          ?.contents
          ?.getContinuation()
      val seenContinuations = mutableSetOf<String>()
      var requestCount = 0
      val maxRequests = 50 // Prevent excessive API calls

      while (continuation != null && requestCount < maxRequests) {
        // Prevent infinite loops by tracking seen continuations
        if (continuation in seenContinuations) {
          break
        }
        seenContinuations.add(continuation)
        requestCount++

        response =
          innerTube
            .browse(
              client = WEB_REMIX,
              continuation = continuation,
            )
            .body<BrowseResponse>()
        songs +=
          response.onResponseReceivedActions
            ?.firstOrNull()
            ?.appendContinuationItemsAction
            ?.continuationItems
            ?.getItems()
            ?.mapNotNull { AlbumPage.getSong(it, album) }
            .orEmpty()
        continuation =
          response.continuationContents
            ?.musicPlaylistShelfContinuation
            ?.continuations
            ?.getContinuation()
      }
      songs
    }

  suspend fun artist(browseId: String): Result<ArtistPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()

    fun mapRuns(runs: List<Run>?): List<Run>? = runs?.map { run ->
      Run(text = ApiText.clean(run.text), navigationEndpoint = run.navigationEndpoint)
    }

    val descriptionRuns =
      response.contents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
        ?.musicDescriptionShelfRenderer
        ?.description
        ?.runs
        ?.let(::mapRuns)
        ?: response.header?.musicImmersiveHeaderRenderer?.description?.runs?.let(::mapRuns)

    ArtistPage(
      artist =
        ArtistItem(
          id = browseId,
          title =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)
              ?: response.header
                ?.musicVisualHeaderRenderer
                ?.title
                ?.runs
                ?.firstOrNull()
                ?.text
                ?.let(ApiText::clean)
              ?: response.header
                ?.musicHeaderRenderer
                ?.title
                ?.runs
                ?.firstOrNull()
                ?.text
                ?.let(ApiText::clean)!!,
          thumbnail =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.thumbnail
              ?.musicThumbnailRenderer
              ?.getThumbnailUrl()
              ?: response.header
                ?.musicVisualHeaderRenderer
                ?.foregroundThumbnail
                ?.musicThumbnailRenderer
                ?.getThumbnailUrl()
              ?: response.header
                ?.musicDetailHeaderRenderer
                ?.thumbnail
                ?.musicThumbnailRenderer
                ?.getThumbnailUrl(),
          channelId =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.subscriptionButton
              ?.subscribeButtonRenderer
              ?.channelId,
          playEndpoint =
            response.contents
              ?.singleColumnBrowseResultsRenderer
              ?.tabs
              ?.firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicShelfRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveListItemRenderer
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint,
          shuffleEndpoint =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.playButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.watchEndpoint
              ?: response.contents
                ?.singleColumnBrowseResultsRenderer
                ?.tabs
                ?.firstOrNull()
                ?.tabRenderer
                ?.content
                ?.sectionListRenderer
                ?.contents
                ?.firstOrNull()
                ?.musicShelfRenderer
                ?.contents
                ?.firstOrNull()
                ?.musicResponsiveListItemRenderer
                ?.navigationEndpoint
                ?.watchPlaylistEndpoint,
          radioEndpoint =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.startRadioButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.watchEndpoint,
        ),
      sections =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull(ArtistPage::fromSectionListRendererContent)!!,
      description = descriptionRuns?.joinToString(separator = "") { it.text },
      subscriberCountText =
        response.header
          ?.musicImmersiveHeaderRenderer
          ?.subscriptionButton2
          ?.subscribeButtonRenderer
          ?.subscriberCountWithSubscribeText
          .extractCountText()
          ?: response.header
            ?.musicImmersiveHeaderRenderer
            ?.subscriptionButton
            ?.subscribeButtonRenderer
            ?.longSubscriberCountText
            .extractCountText()
          ?: response.header
            ?.musicImmersiveHeaderRenderer
            ?.subscriptionButton
            ?.subscribeButtonRenderer
            ?.shortSubscriberCountText
            .extractCountText(),
      monthlyListenerCount =
        response.header?.musicImmersiveHeaderRenderer?.monthlyListenerCount.extractCountText(),
      descriptionRuns = descriptionRuns,
    )
  }

  suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    val sectionContent =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()

    val gridRenderer = sectionContent?.gridRenderer
    val musicCarouselShelfRenderer = sectionContent?.musicCarouselShelfRenderer
    val musicPlaylistShelfRenderer = sectionContent?.musicPlaylistShelfRenderer
    val musicShelfRenderer = sectionContent?.musicShelfRenderer

    when {
      gridRenderer != null -> {
        ArtistItemsPage(
          title =
            gridRenderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text.orEmpty(),
          items =
            gridRenderer.items.mapNotNull {
              it.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
            },
          continuation = gridRenderer.continuations?.getContinuation(),
        )
      }
      musicCarouselShelfRenderer != null -> {
        ArtistItemsPage(
          title =
            musicCarouselShelfRenderer.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              .orEmpty(),
          items =
            musicCarouselShelfRenderer.contents.mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
                ?: content.musicResponsiveListItemRenderer?.let { renderer ->
                  ArtistItemsPage.fromMusicResponsiveListItemRenderer(renderer)
                }
            },
          continuation = null,
        )
      }
      musicShelfRenderer != null -> {
        ArtistItemsPage(
          title =
            musicShelfRenderer.title?.runs?.firstOrNull()?.text
              ?: response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text
              ?: "",
          items =
            musicShelfRenderer.contents?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList(),
          continuation = musicShelfRenderer.continuations?.getContinuation(),
        )
      }
      else -> {
        ArtistItemsPage(
          title =
            response.header
              ?.musicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: "",
          items =
            musicPlaylistShelfRenderer?.contents?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList(),
          continuation = musicPlaylistShelfRenderer?.contents?.getContinuation(),
        )
      }
    }
  }

  suspend fun artistItemsContinuation(continuation: String): Result<ArtistItemsContinuationPage> =
    runCatching {
      val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()

      when {
        response.continuationContents?.gridContinuation != null -> {
          val gridContinuation = response.continuationContents.gridContinuation
          val items =
            gridContinuation.items.mapNotNull {
              it.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
            }
          ArtistItemsContinuationPage(
            items = items,
            continuation =
              if (items.isEmpty()) null else gridContinuation.continuations?.getContinuation(),
          )
        }
        response.continuationContents?.musicPlaylistShelfContinuation != null -> {
          val musicPlaylistShelfContinuation =
            response.continuationContents.musicPlaylistShelfContinuation
          val items =
            musicPlaylistShelfContinuation.contents.getItems().mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            }
          ArtistItemsContinuationPage(
            items = items,
            continuation =
              if (items.isEmpty()) null
              else musicPlaylistShelfContinuation.continuations?.getContinuation(),
          )
        }
        else -> {
          val continuationItems =
            response.onResponseReceivedActions
              ?.firstOrNull()
              ?.appendContinuationItemsAction
              ?.continuationItems
          val items =
            continuationItems?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList()
          ArtistItemsContinuationPage(
            items = items,
            continuation = if (items.isEmpty()) null else continuationItems?.getContinuation(),
          )
        }
      }
    }

  suspend fun playlist(playlistId: String): Result<PlaylistPage> = runCatching {
    if (playlistId.startsWith("RD")) {
      rdPlaylist(playlistId).getOrNull()?.let { return@runCatching it }
    }
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "VL$playlistId", setLogin = true)
        .body<BrowseResponse>()
    val base =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
    val header =
      base?.musicResponsiveHeaderRenderer
        ?: base?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer

    // Podcast shows answer VL browses without a header, or as a plain playlist of every
    // upload (clips included, in upload-list order). Their own MPSP page has the show's
    // details and only its episodes, newest first.
    val vlItems =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.secondaryContents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.let {
          it.musicPlaylistShelfRenderer?.contents?.getItems()
            ?: it.musicShelfRenderer?.contents?.getItems()
        }
        .orEmpty()
    // Unavailable uploads carry no type, so only typed items decide.
    val isPodcastPlaylist =
      vlItems
        .mapNotNull { it.musicVideoType }
        .let { types ->
          types.isNotEmpty() && types.all { it == MUSIC_VIDEO_TYPE_PODCAST_EPISODE }
        }
    if (header == null || isPodcastPlaylist) {
      podcast(playlistId)
        .getOrNull()
        ?.takeIf { it.songs.isNotEmpty() }
        ?.let {
          return@runCatching it
        }
    }

    val editable = base?.musicEditablePlaylistDetailHeaderRenderer != null
    val secondarySectionList =
      response.contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer

    var related = secondarySectionList?.contents?.let { parseRelatedItems(it.drop(1)) }

    if (related.isNullOrEmpty()) {
      secondarySectionList?.continuations?.getContinuation()?.let { continuationToken ->
        val continuationResponse =
          innerTube
            .browse(client = WEB_REMIX, continuation = continuationToken, setLogin = true)
            .body<BrowseResponse>()

        continuationResponse.continuationContents?.sectionListContinuation?.contents?.let {
          val parsed = parseRelatedItems(it)
          if (parsed.isNotEmpty()) {
            related = parsed
          }
        }
      }
    }

    PlaylistPage(
      playlist =
        PlaylistItem(
          id = playlistId,
          title = header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: "",
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = header?.secondSubtitle?.runs?.firstOrNull()?.text,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url
              ?: "",
          playEndpoint = null,
          shuffleEndpoint =
            header
              ?.buttons
              ?.lastOrNull()
              ?.menuRenderer
              ?.items
              ?.firstOrNull()
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          radioEndpoint =
            header
              ?.buttons
              ?.getOrNull(2)
              ?.menuRenderer
              ?.items
              ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          isEditable = editable,
        ),
      songs =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.let { content ->
            content.musicPlaylistShelfRenderer?.contents?.getItems()
              ?: content.musicShelfRenderer?.contents?.getItems()
          }
          ?.mapNotNull { PlaylistPage.fromMusicResponsiveListItemRenderer(it) } ?: emptyList(),
      songsContinuation =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.let { content ->
            content.musicPlaylistShelfRenderer?.contents?.getContinuation()
              ?: content.musicPlaylistShelfRenderer?.continuations?.getContinuation()
              ?: content.musicShelfRenderer?.contents?.getContinuation()
              ?: content.musicShelfRenderer?.continuations?.getContinuation()
          },
      continuation =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.continuations
          ?.getContinuation(),
      related = related?.ifEmpty { null },
    )
  }

  private data class WebPlaylistHeader(
    val title: String?,
    val author: Artist?,
    val songCountText: String?,
    val songCount: Int?,
    val thumbnail: String?,
  )

  /**
   * Radio-style "RD..." playlists (such as YouTube's "New & Trending Songs" editorial stations) are
   * not served by the music browse page. The regular YouTube playlist page lists every track, while
   * the music `next` queue supplies the rich song metadata for the tracks it returns.
   */
  private suspend fun rdPlaylist(playlistId: String): Result<PlaylistPage> = runCatching {
    val webRoot =
      runCatching {
        Json.parseToJsonElement(innerTube.browse(WEB, browseId = "VL$playlistId").bodyAsText())
      }.getOrNull()
    val webHeader = webRoot?.let(::webPlaylistHeader)
    val webSongs = webRoot?.let(::webPlaylistSongs).orEmpty()
    val nextResult =
      runCatching { next(WatchEndpoint(playlistId = playlistId)).getOrThrow() }.getOrNull()
    val richSongs = nextResult?.items.orEmpty().associateBy { it.id }
    val songs =
      when {
        webSongs.isNotEmpty() -> webSongs.map { richSongs[it.id] ?: it }
        richSongs.isNotEmpty() -> richSongs.values.toList()
        else -> throw IllegalStateException("Playlist unavailable")
      }
    val cached = newReleasePlaylistCache[playlistId]
    PlaylistPage(
      playlist =
        PlaylistItem(
          id = playlistId,
          title =
            cached?.title?.takeIf { it.isNotBlank() }
              ?: webHeader?.title?.takeIf { it.isNotBlank() }
              ?: nextResult?.title.orEmpty(),
          author = cached?.author ?: webHeader?.author,
          songCountText = cached?.songCountText ?: webHeader?.songCountText,
          thumbnail = cached?.thumbnail?.takeIf { it.isNotBlank() } ?: webHeader?.thumbnail,
          playEndpoint = WatchEndpoint(playlistId = playlistId),
          shuffleEndpoint = null,
          radioEndpoint = null,
        ),
      songs = songs.distinctBy { it.id },
      songsContinuation = null,
      continuation = null,
    )
  }

  private fun jsonText(element: JsonElement?): String? {
    val obj = element as? JsonObject ?: return null
    return obj["simpleText"].stringOrNull()
      ?: (obj["runs"] as? JsonArray)?.joinToString("") {
        (it as? JsonObject)?.get("text").stringOrNull().orEmpty()
      }
  }

  private fun webPlaylistHeader(root: JsonElement): WebPlaylistHeader? {
    val header = findFirstJsonObject(root, "playlistHeaderRenderer") ?: return null
    val title = jsonText(header["title"])
    val countText = jsonText(header["numVideosText"])
    val count = countText?.filter { it.isDigit() }?.toIntOrNull()
    val authorRun =
      ((header["ownerText"] as? JsonObject)?.get("runs") as? JsonArray)?.firstOrNull()
        as? JsonObject
    val authorName = authorRun?.get("text").stringOrNull()
    val authorId =
      (((authorRun?.get("navigationEndpoint") as? JsonObject)?.get("browseEndpoint")
        as? JsonObject)?.get("browseId")).stringOrNull()
    val thumbnails =
      ((((header["playlistHeaderBanner"] as? JsonObject)
        ?.get("heroPlaylistThumbnailRenderer") as? JsonObject)
        ?.get("thumbnail") as? JsonObject)
        ?.get("thumbnails") as? JsonArray)
    val thumbnail =
      thumbnails.orEmpty().lastOrNull().let { (it as? JsonObject)?.get("url").stringOrNull() }
    return WebPlaylistHeader(
      title = title,
      author = authorName?.let { Artist(name = ApiText.clean(it), id = authorId) },
      songCountText = count?.let { "$it songs" } ?: countText,
      songCount = count,
      thumbnail = thumbnail,
    )
  }

  private fun webPlaylistSongs(root: JsonElement): List<SongItem> {
    val lockups = mutableListOf<JsonObject>()
    fun walk(node: JsonElement) {
      when (node) {
        is JsonObject -> {
          (node["lockupViewModel"] as? JsonObject)?.let { lockup ->
            if (lockup["contentType"].stringOrNull() == "LOCKUP_CONTENT_TYPE_VIDEO") {
              lockups += lockup
            }
          }
          node.values.forEach(::walk)
        }
        is JsonArray -> node.forEach(::walk)
        else -> Unit
      }
    }
    walk(root)
    return lockups.mapNotNull { lockup ->
      val id = lockup["contentId"].stringOrNull() ?: return@mapNotNull null
      val metadata =
        (lockup["metadata"] as? JsonObject)?.get("lockupMetadataViewModel") as? JsonObject
          ?: return@mapNotNull null
      val title = (metadata["title"] as? JsonObject)?.get("content").stringOrNull()
        ?: return@mapNotNull null
      val rows =
        ((metadata["metadata"] as? JsonObject)?.get("contentMetadataViewModel") as? JsonObject)
          ?.get("metadataRows") as? JsonArray
      val firstPart =
        ((rows?.firstOrNull() as? JsonObject)?.get("metadataParts") as? JsonArray)
          ?.firstOrNull() as? JsonObject
      val channel =
        ((firstPart?.get("text") as? JsonObject)?.get("content")).stringOrNull()
      val thumbnailViewModel =
        (lockup["contentImage"] as? JsonObject)?.get("thumbnailViewModel") as? JsonObject
      val thumbnail = largestThumbnailUrl(thumbnailViewModel?.get("image") as? JsonObject)
        ?: return@mapNotNull null
      val durationText =
        (thumbnailViewModel?.get("overlays") as? JsonArray).orEmpty().firstNotNullOfOrNull {
          overlay ->
          val badges =
            (((overlay as? JsonObject)?.get("thumbnailBottomOverlayViewModel")
              as? JsonObject)?.get("badges") as? JsonArray).orEmpty()
          badges.firstNotNullOfOrNull { badge ->
            ((badge as? JsonObject)?.get("thumbnailBadgeViewModel") as? JsonObject)
              ?.get("text")
              .stringOrNull()
          }
        }
      val artists =
        channel
          ?.let(::cleanWebChannelName)
          ?.takeIf { it.isNotEmpty() }
          ?.let { listOf(Artist(name = it, id = null)) }
          .orEmpty()
      SongItem(
        id = id,
        title = ApiText.clean(title),
        artists = artists,
        album = null,
        duration = durationText?.parseTime(),
        musicVideoType = null,
        thumbnail = thumbnail,
        explicit = false,
      )
    }
  }

  private fun cleanWebChannelName(name: String): String =
    name.removeSuffix(" - Topic")
      .replace(Regex(""" and \d+ more$"""), "")
      .trim()

  private fun findFirstJsonObject(element: JsonElement, key: String): JsonObject? {
    when (element) {
      is JsonObject -> {
        (element[key] as? JsonObject)?.let { return it }
        element.values.forEach { value -> findFirstJsonObject(value, key)?.let { return it } }
      }
      is JsonArray -> element.forEach { value ->
        findFirstJsonObject(value, key)?.let { return it }
      }
      else -> Unit
    }
    return null
  }

  /** A podcast show page; [showId] is the show's playlist id (without the `MPSP` prefix). */
  suspend fun podcast(showId: String): Result<PlaylistPage> = runCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = PodcastPage.showBrowseId(showId),
          setLogin = true,
        )
        .body<BrowseResponse>()
    val header =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicResponsiveHeaderRenderer
    val shelf =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.secondaryContents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicShelfRenderer
    val title = header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: ""
    val show = Artist(name = title, id = PodcastPage.showBrowseId(showId))
    PlaylistPage(
      playlist =
        PlaylistItem(
          id = showId,
          title = title,
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = null,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url,
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = true,
        ),
      songs =
        shelf?.contents.orEmpty().mapNotNull { content ->
          content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, show) }
        },
      songsContinuation = shelf?.continuations?.getContinuation(),
      continuation = null,
    )
  }

  private fun parseRelatedItems(contents: List<SectionListRenderer.Content>): List<YTItem> {
    return contents
      .mapNotNull { content ->
        content.musicCarouselShelfRenderer?.let { renderer ->
          renderer.contents
            .mapNotNull { it.musicTwoRowItemRenderer }
            .mapNotNull { RelatedPage.fromMusicTwoRowItemRenderer(it) }
        }
          ?: content.musicShelfRenderer?.let { renderer ->
            renderer.contents?.getItems()?.mapNotNull {
              SearchSummaryPage.fromMusicResponsiveListItemRenderer(it)
            }
          }
      }
      .flatten()
  }

  suspend fun playlistContinuation(continuation: String): Result<PlaylistContinuationPage> =
    runCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
          .body<BrowseResponse>()

      val mainContents: List<MusicShelfRenderer.Content> = emptyList()

      val shelfContents: List<MusicShelfRenderer.Content> =
        response.continuationContents?.musicPlaylistShelfContinuation?.contents ?: emptyList()

      val appendedContents: List<MusicShelfRenderer.Content> =
        response.onResponseReceivedActions
          ?.firstOrNull()
          ?.appendContinuationItemsAction
          ?.continuationItems
          .orEmpty()

      // Podcast show pages continue with a plain shelf of episode rows.
      val episodeContents: List<MusicShelfRenderer.Content> =
        response.continuationContents?.musicShelfContinuation?.contents ?: emptyList()

      val allContents = mainContents + shelfContents + appendedContents + episodeContents

      val songs = allContents.mapNotNull { content: MusicShelfRenderer.Content ->
        content.musicResponsiveListItemRenderer?.let {
          PlaylistPage.fromMusicResponsiveListItemRenderer(it)
        } ?: content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it) }
      }

      val nextContinuation =
        if (songs.isEmpty()) null
        else {
          response.continuationContents
            ?.musicPlaylistShelfContinuation
            ?.continuations
            ?.getContinuation()
            ?: response.continuationContents
              ?.musicShelfContinuation
              ?.continuations
              ?.getContinuation()
            ?: response.onResponseReceivedActions
              ?.firstOrNull()
              ?.appendContinuationItemsAction
              ?.continuationItems
              ?.getContinuation()
        }

      PlaylistContinuationPage(songs = songs, continuation = nextContinuation)
    }

  suspend fun home(
    continuation: String? = null,
    browseId: String = "FEmusic_home",
    params: String? = null,
    country: String? = null,
  ): Result<HomePage> = runCatching {
    if (continuation != null) {
      return@runCatching homeContinuation(continuation).getOrThrow()
    }

    val response = browseResponse(browseId = browseId, params = params, country = country)
    val continuation =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.continuations
        ?.getContinuation()
    val sectionListRender =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
    val sections =
      sectionListRender
        ?.contents
        .orEmpty()
        .mapNotNull { it.musicCarouselShelfRenderer }
        .mapNotNull { HomePage.Section.fromMusicCarouselShelfRenderer(it) }
        .filterNot { it.isStationListenTogether }
        .toMutableList()
    val chips =
      sectionListRender?.header?.chipCloudRenderer?.chips?.mapNotNull {
        HomePage.Chip.fromChipCloudChipRenderer(it)
      }
    HomePage(chips, sections, continuation).filterBlockedArtists().filterDislikedSongs()
  }

  private suspend fun homeContinuation(continuation: String): Result<HomePage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()
    val continuation =
      response.continuationContents?.sectionListContinuation?.continuations?.getContinuation()
    HomePage(
      null,
      response.continuationContents
        ?.sectionListContinuation
        ?.contents
        ?.mapNotNull { it.musicCarouselShelfRenderer }
        ?.mapNotNull { HomePage.Section.fromMusicCarouselShelfRenderer(it) }
        ?.filterNot { it.isStationListenTogether }
        .orEmpty(),
      continuation,
    )
  }

  suspend fun explore(country: String? = null): Result<ExplorePage> = runCatching {
    val response = browseResponse(browseId = "FEmusic_explore", country = country)
    ExplorePage(
      newReleaseAlbums =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.find {
            it.musicCarouselShelfRenderer
              ?.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.moreContentButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.browseEndpoint
              ?.browseId == "FEmusic_new_releases_albums"
          }
          ?.musicCarouselShelfRenderer
          ?.contents
          ?.mapNotNull { it.musicTwoRowItemRenderer }
          ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
          .orEmpty(),
      moodAndGenres =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.find {
            it.musicCarouselShelfRenderer
              ?.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.moreContentButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.browseEndpoint
              ?.browseId == "FEmusic_moods_and_genres"
          }
          ?.musicCarouselShelfRenderer
          ?.contents
          ?.mapNotNull { it.musicNavigationButtonRenderer }
          ?.mapNotNull(MoodAndGenres.Companion::fromMusicNavigationButtonRenderer)
          .orEmpty(),
    )
  }

  /**
   * New albums for a country. YouTube Music's own New Releases feed is worldwide, so for an
   * explicit country the albums are derived from the tracks on that country's "New & Trending
   * Songs" playlists (their album links), falling back to the worldwide feed when YouTube has no
   * song shelf for the country or none of its tracks link an album.
   */
  suspend fun newReleaseAlbums(country: String? = null): Result<List<AlbumItem>> =
    runCatching {
      val code = country?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
      if (code != null) {
        val countryAlbums = countryAlbumsFromSongPlaylists(code)
        if (countryAlbums.isNotEmpty()) return@runCatching countryAlbums
      }
      val response =
        browseResponse(browseId = "FEmusic_new_releases_albums", country = country)
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.gridRenderer
        ?.items
        ?.mapNotNull { it.musicTwoRowItemRenderer }
        ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
        .orEmpty()
    }

  private suspend fun countryAlbumsFromSongPlaylists(country: String): List<AlbumItem> {
    val playlists = songShelfPlaylists(country).take(4)
    if (playlists.isEmpty()) return emptyList()
    val tracks =
      coroutineScope {
          playlists
            .map { playlist ->
              async {
                runCatching { next(WatchEndpoint(playlistId = playlist.id)).getOrThrow().items }
                  .getOrNull()
                  .orEmpty()
              }
            }
            .awaitAll()
        }
        .flatten()
    val albumIds =
      tracks.mapNotNull { it.album?.id }.filter { it.startsWith("MPREb_") }.distinct().take(24)
    if (albumIds.isEmpty()) return emptyList()
    val semaphore = Semaphore(6)
    return coroutineScope {
      albumIds
        .map { albumId ->
          async {
            semaphore.withPermit {
              runCatching { album(albumId, withSongs = false).getOrThrow().album }.getOrNull()
            }
          }
        }
        .awaitAll()
        .filterNotNull()
    }
  }

  private const val MUSIC_CHANNEL_BROWSE_ID = "UC-9-kyTW8ZkZNDHQJ6FgpwQ"
  private const val MUSIC_CHANNEL_HOME_PARAMS = "EghmZWF0dXJlZPIGBAoCMgA%3D"
  private const val SONG_SHELF_CACHE_MILLIS = 5 * 60 * 1000L
  private val NEW_MUSIC_VIDEOS_PLAYLIST_REGEX = Regex("""[?&]list=([A-Za-z0-9_-]+)""")
  private val newReleasePlaylistCache =
    java.util.concurrent.ConcurrentHashMap<String, PlaylistItem>()
  private val songShelfCache = mutableMapOf<String, Pair<Long, List<PlaylistItem>>>()
  private val NEW_MUSIC_VIDEOS_TITLES =
    setOf(
      "new music videos",
      "new music video",
      "die neuesten musikvideos",
      "video klip terbaru",
      "新着ミュージックビデオ",
      "nouveaux clips",
      "nouveaux clips vidéo",
      "novos vídeos",
      "novos clipes",
      "nuevos videos musicales",
      "nuevos vídeos musicales",
      "videos musicales nuevos",
      "yeni müzik videoları",
      "أجدد الفيدوهات",
      "nowe teledyski",
      "새로운 뮤직비디오",
      "최신 뮤직비디오",
      "nuovi video musicali",
      "новые музыкальные видео",
    )

  private suspend fun musicChannelHome(country: String): JsonElement? =
    runCatching {
      val body =
        innerTube
          .browse(
            WEB,
            browseId = MUSIC_CHANNEL_BROWSE_ID,
            params = MUSIC_CHANNEL_HOME_PARAMS,
            // English keeps shelf titles and card badges predictable; the country still comes
            // from gl, which is what actually changes the channel's sections.
            localeOverride = YouTubeLocale(gl = country, hl = "en"),
          )
          .bodyAsText()
      Json.parseToJsonElement(body)
    }.getOrNull()

  private fun musicChannelShelves(
    element: JsonElement,
    predicate: (JsonObject) -> Boolean,
  ): List<JsonObject> {
    val result = mutableListOf<JsonObject>()
    fun walk(node: JsonElement) {
      when (node) {
        is JsonObject -> {
          (node["richShelfRenderer"] as? JsonObject)?.let { shelf ->
            if (predicate(shelf)) result += shelf
          }
          node.values.forEach(::walk)
        }
        is JsonArray -> node.forEach(::walk)
        else -> Unit
      }
    }
    walk(element)
    return result
  }

  /**
   * The "New & Trending Songs" shelf can be identified without relying on its localized title:
   * it is the shelf holding the editorial "RELEASED" card, whose id is an "RDCLAK5uy_..."
   * radio playlist.
   */
  private fun isNewTrendingSongsShelf(shelf: JsonObject): Boolean {
    val title = shelfTitle(shelf)
    if (title.contains("trending") && title.contains("song")) return true
    return (shelf["contents"] as? JsonArray).orEmpty().any { entry ->
      val lockup =
        ((((entry as? JsonObject)?.get("richItemRenderer") as? JsonObject)?.get("content")
          as? JsonObject)?.get("lockupViewModel") as? JsonObject) ?: return@any false
      if (lockup["contentType"].stringOrNull() != "LOCKUP_CONTENT_TYPE_STATION") return@any false
      val id = lockup["contentId"].stringOrNull().orEmpty()
      if (!id.startsWith("RDCLAK5uy_")) return@any false
      val cardTitle =
        (((lockup["metadata"] as? JsonObject)?.get("lockupMetadataViewModel") as? JsonObject)
          ?.get("title") as? JsonObject)
          ?.get("content")
          .stringOrNull()
      cardTitle.equals("RELEASED", ignoreCase = true)
    }
  }

  private fun shelfTitle(shelf: JsonObject): String =
    shelf["title"]?.let { titleElement ->
      val obj = titleElement as? JsonObject
      obj?.get("simpleText")?.jsonPrimitive?.contentOrNull
        ?: obj?.get("runs")?.jsonArray?.joinToString("") {
          (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
        }
    }.orEmpty().trim().lowercase()

  /**
   * Country-specific "New & Trending Songs" playlists: the cards of that shelf on YouTube's Music
   * page (youtube.com/music, the "Music" channel), whose shelves follow the request location
   * (`gl`). Its cards are editorial playlists ("RELEASED", "New Rock", ...) exposed as radio-style
   * ids ("RD..."). Returns an empty list when YouTube has no such shelf for [country] so callers
   * can fall back to the country's charts.
   */
  suspend fun newReleaseSongPlaylists(country: String? = null): Result<List<PlaylistItem>> =
    runCatching {
      val code = country?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        ?: return@runCatching emptyList()
      songShelfPlaylists(code)
    }

  private suspend fun songShelfPlaylists(country: String): List<PlaylistItem> {
    val now = System.currentTimeMillis()
    synchronized(songShelfCache) {
      songShelfCache[country]?.let { (cachedAt, playlists) ->
        if (now - cachedAt < SONG_SHELF_CACHE_MILLIS) return playlists
      }
    }
    val home = musicChannelHome(country) ?: return emptyList()
    val playlists =
      musicChannelShelves(home, ::isNewTrendingSongsShelf)
        .flatMap(::parseSongShelfPlaylists)
        .distinctBy { it.id }
    if (playlists.isNotEmpty()) {
      playlists.forEach { newReleasePlaylistCache[it.id] = it }
      synchronized(songShelfCache) { songShelfCache[country] = now to playlists }
    }
    return playlists
  }

  private fun JsonElement?.stringOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull

  private fun parseSongShelfPlaylists(shelf: JsonObject): List<PlaylistItem> =
    (shelf["contents"] as? JsonArray).orEmpty().mapNotNull { entry ->
      val content =
        ((entry as? JsonObject)?.get("richItemRenderer") as? JsonObject)?.get("content")
          as? JsonObject ?: return@mapNotNull null
      val lockup = content["lockupViewModel"] as? JsonObject ?: return@mapNotNull null
      val id =
        lockup["contentId"].stringOrNull()?.takeIf { it.isNotEmpty() }
          ?: return@mapNotNull null
      val metadata =
        (lockup["metadata"] as? JsonObject)?.get("lockupMetadataViewModel") as? JsonObject
          ?: return@mapNotNull null
      val title =
        (metadata["title"] as? JsonObject)?.get("content").stringOrNull()
          ?: return@mapNotNull null
      val rows =
        ((metadata["metadata"] as? JsonObject)?.get("contentMetadataViewModel") as? JsonObject)
          ?.get("metadataRows") as? JsonArray
      val firstText =
        (((rows?.firstOrNull() as? JsonObject)?.get("metadataParts") as? JsonArray)
          ?.firstOrNull() as? JsonObject)
          ?.get("text") as? JsonObject
      val authorName = firstText?.get("content").stringOrNull()
      val authorId =
        ((firstText?.get("commandRuns") as? JsonArray)?.firstOrNull() as? JsonObject)
          ?.let { run ->
            ((((run["onTap"] as? JsonObject)?.get("innertubeCommand") as? JsonObject)
              ?.get("browseEndpoint") as? JsonObject)
              ?.get("browseId")).stringOrNull()
          }
      val thumbnailViewModel =
        ((((lockup["contentImage"] as? JsonObject)?.get("collectionThumbnailViewModel")
          as? JsonObject)?.get("primaryThumbnail") as? JsonObject)
          ?.get("thumbnailViewModel") as? JsonObject)
      val thumbnail = largestThumbnailUrl(thumbnailViewModel?.get("image") as? JsonObject)
      val songCountText =
        (thumbnailViewModel?.get("overlays") as? JsonArray).orEmpty().firstNotNullOfOrNull {
          overlay ->
          val badges =
            (((overlay as? JsonObject)?.get("thumbnailOverlayBadgeViewModel")
              as? JsonObject)?.get("thumbnailBadges") as? JsonArray).orEmpty()
          badges.firstNotNullOfOrNull { badge ->
            ((badge as? JsonObject)?.get("thumbnailBadgeViewModel") as? JsonObject)
              ?.get("text")
              .stringOrNull()
          }
        }
      PlaylistItem(
        id = id,
        title = title,
        author = authorName?.let { Artist(name = ApiText.clean(it), id = authorId) },
        songCountText = songCountText,
        thumbnail = thumbnail,
        playEndpoint = WatchEndpoint(playlistId = id),
        shuffleEndpoint = null,
        radioEndpoint = null,
      )
    }

  private fun largestThumbnailUrl(image: JsonObject?): String? =
    (image?.get("sources") as? JsonArray)
      ?.mapNotNull { source ->
        val obj = source as? JsonObject ?: return@mapNotNull null
        val url = obj["url"].stringOrNull() ?: return@mapNotNull null
        url to (obj["width"].stringOrNull()?.toIntOrNull() ?: 0)
      }
      ?.maxByOrNull { it.second }
      ?.first

  /**
   * Country-specific "New Music Videos" playlist from YouTube's Music page. That page's shelves
   * follow the request location (`gl`), unlike YouTube Music's global New Releases feeds. Returns
   * an empty list when YouTube has no such shelf for [country] (e.g. the US currently shows "New
   * This Week" instead).
   */
  suspend fun newReleaseVideos(country: String? = null): Result<List<SongItem>> = runCatching {
    val code = country?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
      ?: return@runCatching emptyList()
    val home = musicChannelHome(code) ?: return@runCatching emptyList()
    val shelf =
      musicChannelShelves(home) { shelf -> isNewMusicVideosTitle(shelfTitle(shelf)) }
        .firstOrNull()
        ?: return@runCatching emptyList()
    val playlistId =
      listOfNotNull(shelf["endpoint"], shelf["showMoreButton"]).firstNotNullOfOrNull { source ->
        NEW_MUSIC_VIDEOS_PLAYLIST_REGEX.find(source.toString())?.groupValues?.getOrNull(1)
      } ?: return@runCatching emptyList()
    playlist(playlistId).getOrThrow().songs
  }

  private fun isNewMusicVideosTitle(title: String): Boolean =
    title in NEW_MUSIC_VIDEOS_TITLES || (title.contains("music video") && title.contains("new"))

  suspend fun moodAndGenres(): Result<List<MoodAndGenres>> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = "FEmusic_moods_and_genres").body<BrowseResponse>()
    response.contents
      ?.singleColumnBrowseResultsRenderer
      ?.tabs
      ?.firstOrNull()
      ?.tabRenderer
      ?.content
      ?.sectionListRenderer
      ?.contents!!
      .mapNotNull(MoodAndGenres.Companion::fromSectionListRendererContent)
  }

  suspend fun browse(browseId: String, params: String?): Result<BrowseResult> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body<BrowseResponse>()
    BrowseResult.fromBrowseResponse(response)
  }

  suspend fun library(browseId: String, tabIndex: Int = 0): Result<LibraryPage> {
    println("[UPLOAD_DEBUG] library() called with browseId=$browseId, tabIndex=$tabIndex")
    return runCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, browseId = browseId, setLogin = true)
          .body<BrowseResponse>()

      val tabs = response.contents?.singleColumnBrowseResultsRenderer?.tabs
      println("[UPLOAD_DEBUG] tabs count: ${tabs?.size ?: 0}")

      // Debug: log the structure for uploaded songs browseId
      if (browseId == "FEmusic_library_privately_owned_tracks") {
        println("[UPLOAD_DEBUG] Raw response.contents: ${response.contents}")
        tabs?.forEachIndexed { idx, tab ->
          println(
            "[UPLOAD_DEBUG] Tab $idx: tabRenderer.content null? ${tab.tabRenderer.content == null}",
          )
          println(
            "[UPLOAD_DEBUG] Tab $idx: sectionListRenderer null? ${tab.tabRenderer.content?.sectionListRenderer == null}",
          )
          println(
            "[UPLOAD_DEBUG] Tab $idx: sectionListRenderer.contents size: ${tab.tabRenderer.content?.sectionListRenderer?.contents?.size ?: 0}",
          )
          tab.tabRenderer.content?.sectionListRenderer?.contents?.forEachIndexed { cIdx, content ->
            println(
              "[UPLOAD_DEBUG] Tab $idx Content $cIdx: gridRenderer=${content.gridRenderer != null}, musicShelfRenderer=${content.musicShelfRenderer != null}",
            )
          }
        }
      }

      val contents =
        if (tabs != null && tabs.size >= tabIndex) {
          tabs[tabIndex].tabRenderer.content?.sectionListRenderer?.contents?.firstOrNull()
        } else {
          println("[UPLOAD_DEBUG] No tabs or tabIndex out of range")
          null
        }

      println("[UPLOAD_DEBUG] contents null? ${contents == null}")
      println("[UPLOAD_DEBUG] gridRenderer null? ${contents?.gridRenderer == null}")
      println("[UPLOAD_DEBUG] musicShelfRenderer null? ${contents?.musicShelfRenderer == null}")

      when {
        contents?.gridRenderer != null -> {
          val gridItems = contents.gridRenderer.items
          println("[UPLOAD_DEBUG] gridRenderer items count: ${gridItems.size}")
          val twoRowItems = gridItems.mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
          println("[UPLOAD_DEBUG] musicTwoRowItemRenderer count: ${twoRowItems.size}")
          val parsedItems = twoRowItems.mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) }
          println("[UPLOAD_DEBUG] Successfully parsed items: ${parsedItems.size}")
          LibraryPage(
            items = parsedItems,
            continuation = contents.gridRenderer.continuations?.getContinuation(),
          )
        }
        else -> { // contents?.musicShelfRenderer != null
          val shelfContents = contents?.musicShelfRenderer?.contents
          println("[UPLOAD_DEBUG] musicShelfRenderer contents count: ${shelfContents?.size ?: 0}")
          if (shelfContents == null) {
            println("[UPLOAD_DEBUG] ERROR: musicShelfRenderer contents is null!")
            throw IllegalStateException("No content found for browseId=$browseId")
          }
          val listItemRenderers =
            shelfContents.mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
          println("[UPLOAD_DEBUG] musicResponsiveListItemRenderer count: ${listItemRenderers.size}")

          listItemRenderers.forEachIndexed { index, renderer ->
            println(
              "[UPLOAD_DEBUG] Item $index: isSong=${renderer.isSong}, isArtist=${renderer.isArtist}, isAlbum=${renderer.isAlbum}, isPlaylist=${renderer.isPlaylist}",
            )
            println("[UPLOAD_DEBUG] Item $index: playlistItemData=${renderer.playlistItemData}")
            println("[UPLOAD_DEBUG] Item $index: flexColumns count=${renderer.flexColumns.size}")
            renderer.flexColumns.forEachIndexed { colIdx, col ->
              println(
                "[UPLOAD_DEBUG] Item $index flexColumn $colIdx: ${col.musicResponsiveListItemFlexColumnRenderer.text?.runs?.map { it.text }}",
              )
            }
            println(
              "[UPLOAD_DEBUG] Item $index: thumbnail=${renderer.thumbnail?.musicThumbnailRenderer?.thumbnail}",
            )
          }

          val parsedItems = listItemRenderers.mapNotNull { renderer ->
            val result = LibraryPage.fromMusicResponsiveListItemRenderer(renderer)
            if (result == null) {
              println(
                "[UPLOAD_DEBUG] Failed to parse renderer: videoId=${renderer.playlistItemData?.videoId}",
              )
            }
            result
          }
          println("[UPLOAD_DEBUG] Successfully parsed items: ${parsedItems.size}")
          parsedItems.filterIsInstance<SongItem>().forEach { song ->
            println(
              "[UPLOAD_DEBUG] Parsed song: id=${song.id}, title=${song.title}, artists=${song.artists.map { it.name }}",
            )
          }
          LibraryPage(
            items = parsedItems,
            continuation = contents.musicShelfRenderer.continuations?.getContinuation(),
          )
        }
      }
    }
      .onFailure { e ->
        println(
          "[UPLOAD_DEBUG] library() EXCEPTION for browseId=$browseId: ${e::class.simpleName}: ${e.message}",
        )
        e.printStackTrace()
      }
  }

  suspend fun libraryContinuation(continuation: String) = runCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
        .body<BrowseResponse>()

    val contents = response.continuationContents

    when {
      contents?.gridContinuation != null -> {
        LibraryContinuationPage(
          items =
            contents.gridContinuation.items
              .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
              .mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) },
          continuation = contents.gridContinuation.continuations?.getContinuation(),
        )
      }
      else -> { // contents?.musicShelfContinuation != null
        LibraryContinuationPage(
          items =
            contents
              ?.musicShelfContinuation
              ?.contents!!
              .mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
              .mapNotNull { LibraryPage.fromMusicResponsiveListItemRenderer(it) },
          continuation = contents.musicShelfContinuation.continuations?.getContinuation(),
        )
      }
    }
  }

  suspend fun libraryRecentActivity(): Result<LibraryPage> = runCatching {
    val continuation = LibraryFilter.FILTER_RECENT_ACTIVITY.value

    val response =
      innerTube
        .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
        .body<BrowseResponse>()

    val gridItems =
      response.continuationContents
        ?.sectionListContinuation
        ?.contents
        ?.firstOrNull()
        ?.gridRenderer
        ?.items

    if (gridItems == null) {
      return@runCatching LibraryPage(items = emptyList(), continuation = null)
    }

    val items =
      gridItems
        .mapNotNull {
          it.musicTwoRowItemRenderer?.let { renderer ->
            LibraryPage.fromMusicTwoRowItemRenderer(renderer)
          }
        }
        .toMutableList()

    /*
     * We need to fetch the artist page when accessing the library because it allows to have
     * a proper playEndpoint, which is needed to correctly report the playing indicator in
     * the home page.
     *
     * Despite this, we need to use the old thumbnail because it's the proper format for a
     * square picture, which is what we need.
     */
    items.forEachIndexed { index, item ->
      if (item is ArtistItem) {
        artist(item.id).getOrNull()?.artist?.let { fetchedArtist ->
          items[index] = fetchedArtist.copy(thumbnail = item.thumbnail)
        }
      }
    }

    LibraryPage(items = items, continuation = null)
  }

  /**
   * Browse with an explicit country selection, like the charts page. YouTube only honours the
   * country menu when it is sent as formData (selectedValues); the request locale alone is
   * ignored for signed-in Home / New Releases, so those kept showing the account/IP country
   * even after the content country was changed. Falls back to a plain browse (locale only)
   * when YouTube does not accept the country for this page, so Home never ends up empty.
   */
  private suspend fun browseResponse(
    browseId: String,
    params: String? = null,
    country: String? = null,
  ): BrowseResponse {
    val code = country?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    if (code == null) {
      return innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body()
    }
    // Guest + explicit country: the stored visitorData was minted for the IP country and
    // overrides "gl" server-side (verified live: same gl, with visitorData the feed barely
    // changes; without it only ~34/60 top items overlap between US and VN). So for guests
    // drop visitorData and send the chosen country as the request locale gl. Signed-in
    // requests keep their session (visitorData + dataSyncId) but also send the chosen gl,
    // otherwise the picker would be a no-op for signed-in users.
    val isGuest = innerTube.cookie.isNullOrEmpty()
    val localeOverride = YouTubeLocale(gl = code, hl = innerTube.locale.hl)
    val dropVisitor = isGuest
    return try {
      val response =
        innerTube
          .browse(
            WEB_REMIX,
            browseId = browseId,
            params = params,
            formData = BrowseBody.FormData(listOf(code)),
            localeOverride = localeOverride,
            visitorIdOverride = null,
            useVisitorIdOverride = dropVisitor,
          )
          .body<BrowseResponse>()
      if (response.contents == null) {
        throw IllegalStateException("Empty browse response for country $code")
      }
      response
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body()
    }
  }

  /**
   * YouTube Music charts. [country] is an ISO code such as "IT", or [ChartsPage.WORLDWIDE]; null
   * lets YouTube pick from the request locale.
   */
  suspend fun getChartsPage(
    country: String? = null,
    continuation: String? = null,
  ): Result<ChartsPage> = runCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = "FEmusic_charts",
          continuation = continuation,
          formData =
            country
              ?.takeIf { continuation == null && it.isNotBlank() }
              ?.let { BrowseBody.FormData(listOf(it.uppercase())) },
        )
        .body<BrowseResponse>()
    ChartsPage.fromBrowseResponse(response)
  }

  suspend fun musicHistory() = runCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "FEmusic_history", setLogin = true)
        .body<BrowseResponse>()

    HistoryPage(
      sections =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull {
            it.musicShelfRenderer?.let { musicShelfRenderer ->
              HistoryPage.fromMusicShelfRenderer(musicShelfRenderer)
            }
          },
    )
  }

  suspend fun likeVideo(videoId: String, like: Boolean) = runCatching {
    if (like) innerTube.likeVideo(WEB_REMIX, videoId) else innerTube.unlikeVideo(WEB_REMIX, videoId)
  }

  suspend fun likePlaylist(playlistId: String, like: Boolean) = runCatching {
    if (like) innerTube.likePlaylist(WEB_REMIX, playlistId)
    else innerTube.unlikePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun subscribeChannel(channelId: String, subscribe: Boolean) = runCatching {
    if (subscribe) innerTube.subscribeChannel(WEB_REMIX, channelId)
    else innerTube.unsubscribeChannel(WEB_REMIX, channelId)
  }

  suspend fun getChannelId(browseId: String): String {
    artist(browseId).onSuccess {
      return it.artist.channelId ?: ""
    }
    return ""
  }

  suspend fun addToPlaylist(playlistId: String, videoId: String) = runCatching {
    innerTube.addToPlaylist(WEB_REMIX, playlistId, videoId)
  }

  suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String) = runCatching {
    innerTube.addPlaylistToPlaylist(WEB_REMIX, playlistId, addPlaylistId)
  }

  suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String) =
    runCatching {
      innerTube.removeFromPlaylist(WEB_REMIX, playlistId, videoId, setVideoId)
    }

  suspend fun moveSongPlaylist(
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) = runCatching {
    innerTube.moveSongPlaylist(WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
  }

  fun createPlaylist(title: String) = runBlocking {
    innerTube.createPlaylist(WEB_REMIX, title).body<CreatePlaylistResponse>().playlistId
  }

  suspend fun renamePlaylist(playlistId: String, name: String) = runCatching {
    innerTube.renamePlaylist(WEB_REMIX, playlistId, name)
  }

  suspend fun uploadCustomThumbnailLink(playlistId: String, image: ByteArray) = runCatching {
    val uploadUrl =
      innerTube.getUploadCustomThumbnailLink(WEB_REMIX, image.size).headers["x-guploader-uploadid"]
    val blobReq = innerTube.uploadCustomThumbnail(WEB_REMIX, uploadUrl!!, image)
    val blobId = Json.decodeFromString<ImageUploadResponse>(blobReq.bodyAsText()).encryptedBlobId
    innerTube
      .setThumbnailPlaylist(WEB_REMIX, playlistId, blobId)
      .body<EditPlaylistResponse>()
      .newHeader
      ?.musicEditablePlaylistDetailHeaderRenderer
      ?.header
      ?.musicResponsiveHeaderRenderer
      ?.thumbnail
      ?.musicThumbnailRenderer
      ?.getThumbnailUrl()
  }

  suspend fun removeThumbnailPlaylist(playlistId: String) = runCatching {
    innerTube
      .removeThumbnailPlaylist(WEB_REMIX, playlistId)
      .body<EditPlaylistResponse>()
      .newHeader
      ?.musicEditablePlaylistDetailHeaderRenderer
      ?.header
      ?.musicResponsiveHeaderRenderer
      ?.thumbnail
      ?.musicThumbnailRenderer
      ?.getThumbnailUrl()
  }

  suspend fun deletePlaylist(playlistId: String) = runCatching {
    innerTube.deletePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun player(
    videoId: String,
    playlistId: String? = null,
    client: YouTubeClient,
    signatureTimestamp: Int? = null,
    poToken: String? = null,
  ): Result<PlayerResponse> = runCatching {
    innerTube
      .player(client, videoId, playlistId, signatureTimestamp, poToken)
      .body<PlayerResponse>()
  }

  /** A client playback nonce, which ties together the reports about one playback. */
  fun newPlaybackNonce(): String =
    (1..16)
      .map {
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"[
          Random.Default.nextInt(0, 64)]
      }
      .joinToString("")

  /** Tells YouTube how far a playback got, which is what it shows as an episode's progress. */
  suspend fun reportWatchtime(
    watchtimeUrl: String,
    cpn: String,
    startSeconds: Double,
    positionSeconds: Double,
    lengthSeconds: Double,
    elapsedSeconds: Double,
    paused: Boolean,
  ): Result<Int> = runCatching {
    innerTube
      .reportWatchtime(
        url = watchtimeUrl.replace("https://s.youtube.com", "https://music.youtube.com"),
        cpn = cpn,
        startSeconds = startSeconds,
        positionSeconds = positionSeconds,
        lengthSeconds = lengthSeconds,
        elapsedSeconds = elapsedSeconds,
        state = if (paused) "paused" else "playing",
      )
      .status
      .value
  }

  suspend fun registerPlayback(
    playlistId: String? = null,
    playbackTracking: String,
    cpn: String = newPlaybackNonce(),
  ) = runCatching {
    val playbackUrl =
      playbackTracking.replace(
        "https://s.youtube.com",
        "https://music.youtube.com",
      )

    innerTube.registerPlayback(url = playbackUrl, playlistId = playlistId, cpn = cpn)
  }

  suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> =
    runCatching {
      val response =
        innerTube
          .next(
            WEB_REMIX,
            endpoint.videoId,
            endpoint.playlistId,
            endpoint.playlistSetVideoId,
            endpoint.index,
            endpoint.params,
            continuation,
          )
          .body<NextResponse>()
      val playlistPanelRenderer =
        response.continuationContents?.playlistPanelContinuation
          ?: response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.get(0)
            ?.tabRenderer
            ?.content
            ?.musicQueueRenderer
            ?.content
            ?.playlistPanelRenderer!!
      val title =
        response.contents.singleColumnMusicWatchNextResultsRenderer
          ?.tabbedRenderer
          ?.watchNextTabbedResultsRenderer
          ?.tabs
          ?.get(0)
          ?.tabRenderer
          ?.content
          ?.musicQueueRenderer
          ?.header
          ?.musicQueueHeaderRenderer
          ?.subtitle
          ?.runs
          ?.firstOrNull()
          ?.text
      val items =
        playlistPanelRenderer.contents.mapNotNull { content ->
          content.playlistPanelVideoRenderer?.let(NextPage::fromPlaylistPanelVideoRenderer)?.let {
            it to content.playlistPanelVideoRenderer.selected
          }
        }
      val songs = items.map { it.first }
      val currentIndex = items.indexOfFirst { it.second }.takeIf { it != -1 }

      // load automix items
      playlistPanelRenderer.contents
        .lastOrNull()
        ?.automixPreviewVideoRenderer
        ?.content
        ?.automixPlaylistVideoRenderer
        ?.navigationEndpoint
        ?.watchPlaylistEndpoint
        ?.let { watchPlaylistEndpoint ->
          return@runCatching next(watchPlaylistEndpoint).getOrThrow().let { result ->
            result.copy(
              title = title,
              items = (songs + result.items).filterBlockedArtists().filterDislikedSongs(),
              lyricsEndpoint =
                response.contents.singleColumnMusicWatchNextResultsRenderer
                  ?.tabbedRenderer
                  ?.watchNextTabbedResultsRenderer
                  ?.tabs
                  ?.getOrNull(1)
                  ?.tabRenderer
                  ?.endpoint
                  ?.browseEndpoint,
              relatedEndpoint =
                response.contents.singleColumnMusicWatchNextResultsRenderer
                  ?.tabbedRenderer
                  ?.watchNextTabbedResultsRenderer
                  ?.tabs
                  ?.getOrNull(2)
                  ?.tabRenderer
                  ?.endpoint
                  ?.browseEndpoint,
              currentIndex = currentIndex,
              endpoint = watchPlaylistEndpoint,
            )
          }
        }
      NextResult(
        title = title,
        items = songs.filterBlockedArtists().filterDislikedSongs(),
        currentIndex = currentIndex,
        lyricsEndpoint =
          response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.getOrNull(1)
            ?.tabRenderer
            ?.endpoint
            ?.browseEndpoint,
        relatedEndpoint =
          response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.getOrNull(2)
            ?.tabRenderer
            ?.endpoint
            ?.browseEndpoint,
        continuation = playlistPanelRenderer.continuations?.getContinuation(),
        endpoint = endpoint,
      )
    }

  suspend fun fetchTasteSignals(videoId: String): Result<TasteSignals> = runCatching {
    val response =
      innerTube
        .next(
          WEB_REMIX,
          videoId = videoId,
          playlistId = null,
          playlistSetVideoId = null,
          index = null,
          params = null,
        )
        .body<NextResponse>()
    parseTasteSignals(videoId, response)
  }

  fun parseTasteSignals(videoId: String, response: NextResponse): TasteSignals {
    val moodKeywords =
      setOf(
        "chill",
        "relax",
        "relaxing",
        "workout",
        "fitness",
        "focus",
        "study",
        "party",
        "dance",
        "club",
        "sleep",
        "sad",
        "heartbreak",
        "happy",
        "feel good",
        "energetic",
        "energy",
        "romance",
        "romantic",
        "commute",
        "drive",
        "driving",
        "dark",
        "deep cuts",
        "familiar",
        "discover",
        "upbeat",
        "peaceful",
        "calm",
        "hype",
        "intense",
        "late night",
      )
    val genreKeywords =
      setOf(
        "pop",
        "rock",
        "hip hop",
        "hip-hop",
        "rap",
        "r&b",
        "rnb",
        "soul",
        "indie",
        "alternative",
        "electronic",
        "edm",
        "metal",
        "punk",
        "jazz",
        "blues",
        "country",
        "folk",
        "classical",
        "latin",
        "reggae",
        "ambient",
        "acoustic",
        "lo-fi",
        "lofi",
        "k-pop",
        "kpop",
        "j-pop",
        "jpop",
        "soundtrack",
        "trap",
        "house",
        "techno",
        "funk",
        "disco",
        "synthwave",
        "afrobeats",
        "reggaeton",
        "heavy metal",
        "hard rock",
        "classic rock",
        "folk rock",
      )

    val extractedStrings = mutableListOf<String>()

    val tabs =
      response.contents.singleColumnMusicWatchNextResultsRenderer
        ?.tabbedRenderer
        ?.watchNextTabbedResultsRenderer
        ?.tabs
        .orEmpty()

    for (tab in tabs) {
      val content = tab.tabRenderer.content ?: continue

      // Chips from SectionListRenderer header
      content.sectionListRenderer?.header?.chipCloudRenderer?.chips?.forEach { chip ->
        chip.chipCloudChipRenderer.text?.runs?.forEach { run ->
          if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
        }
      }

      // Shelf titles and items
      content.sectionListRenderer?.contents?.forEach { c ->
        c.musicShelfRenderer?.title?.runs?.forEach { run ->
          if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
        }
        c.musicShelfRenderer?.contents?.forEach { shelfContent ->
          shelfContent.musicResponsiveListItemRenderer?.flexColumns?.forEach { flexCol ->
            flexCol.musicResponsiveListItemFlexColumnRenderer.text?.runs?.forEach { run ->
              if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
            }
          }
        }
        c.musicCarouselShelfRenderer
          ?.header
          ?.musicCarouselShelfBasicHeaderRenderer
          ?.title
          ?.runs
          ?.forEach { run ->
            if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
          }
      }

      // Subtitle runs from Queue header
      content.musicQueueRenderer?.header?.musicQueueHeaderRenderer?.subtitle?.runs?.forEach { run ->
        if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
      }
    }

    val genres = mutableListOf<String>()
    val moodTags = mutableListOf<String>()

    for (raw in extractedStrings) {
      val lower = raw.lowercase()
      var matched = false
      for (genre in genreKeywords) {
        if (lower == genre || "\\b${Regex.escape(genre)}\\b".toRegex().containsMatchIn(lower)) {
          genres.add(genre)
          matched = true
        }
      }
      for (mood in moodKeywords) {
        if (lower == mood || "\\b${Regex.escape(mood)}\\b".toRegex().containsMatchIn(lower)) {
          moodTags.add(mood)
          matched = true
        }
      }
      if (!matched && lower.length in 3..25 && !lower.contains("http")) {
        if (lower.contains("mix") || lower.contains("radio") || lower.contains("station")) {
          val cleaned = lower.replace("mix", "").replace("radio", "").replace("station", "").trim()
          if (cleaned.isNotBlank()) genres.add(cleaned)
        }
      }
    }

    return TasteSignals(
      videoId = videoId,
      genres = genres.distinct(),
      moodTags = moodTags.distinct(),
    )
  }

  suspend fun lyrics(endpoint: BrowseEndpoint): Result<String?> = runCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    response.contents
      ?.sectionListRenderer
      ?.contents
      ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
      ?.musicDescriptionShelfRenderer
      ?.description
      ?.runs
      ?.joinToString(separator = "") { it.text }
  }

  suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = runCatching {
    val response = innerTube.browse(WEB_REMIX, endpoint.browseId).body<BrowseResponse>()
    val songs = mutableListOf<SongItem>()
    val albums = mutableListOf<AlbumItem>()
    val artists = mutableListOf<ArtistItem>()
    val playlists = mutableListOf<PlaylistItem>()

    fun addItem(item: YTItem, renderer: MusicResponsiveListItemRenderer?) {
      when (item) {
        is SongItem -> {
          val isAudioTrack =
            renderer
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint
              ?.watchEndpointMusicSupportedConfigs
              ?.watchEndpointMusicConfig
              ?.musicVideoType == MUSIC_VIDEO_TYPE_ATV
          if (isAudioTrack) {
            songs.add(item)
          }
        }
        is AlbumItem -> albums.add(item)
        is ArtistItem -> artists.add(item)
        is PlaylistItem -> playlists.add(item)
      }
    }

    response.contents?.sectionListRenderer?.contents?.forEach { sectionContent ->
      // Music Carousel
      sectionContent.musicCarouselShelfRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
            ?: content.musicTwoRowItemRenderer?.let(
              RelatedPage.Companion::fromMusicTwoRowItemRenderer,
            )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }

      // Music Shelf
      sectionContent.musicShelfRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }

      // Item Section
      sectionContent.itemSectionRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }
    }
    RelatedPage(songs, albums, artists, playlists)
  }

  suspend fun queue(
    videoIds: List<String>? = null,
    playlistId: String? = null,
  ): Result<List<SongItem>> = runCatching {
    if (videoIds != null) {
      assert(videoIds.size <= MAX_GET_QUEUE_SIZE) // Max video limit
    }
    innerTube
      .getQueue(WEB_REMIX, videoIds, playlistId)
      .body<GetQueueResponse>()
      .queueDatas
      .mapNotNull {
        it.content.playlistPanelVideoRenderer?.let { renderer ->
          NextPage.fromPlaylistPanelVideoRenderer(renderer)
        }
      }
  }

  suspend fun transcript(videoId: String): Result<String> = runCatching {
    val response = innerTube.getTranscript(WEB, videoId).body<GetTranscriptResponse>()
    response.actions
      ?.firstOrNull()
      ?.updateEngagementPanelAction
      ?.content
      ?.transcriptRenderer
      ?.body
      ?.transcriptBodyRenderer
      ?.cueGroups
      ?.joinToString(separator = "\n") { group ->
        val time = group.transcriptCueGroupRenderer.cues[0].transcriptCueRenderer.startOffsetMs
        val text =
          group.transcriptCueGroupRenderer.cues[0]
            .transcriptCueRenderer
            .cue
            .simpleText
            .trim('♪')
            .trim(' ')
        "[%02d:%02d.%03d]$text".format(time / 60000, (time / 1000) % 60, time % 1000)
      }!!
  }

  suspend fun visitorData(): Result<String> = runCatching {
    Json.parseToJsonElement(innerTube.getSwJsData().bodyAsText().substring(5))
      .jsonArray[0]
      .jsonArray[2]
      .jsonArray
      .first {
        (it as? JsonPrimitive)?.contentOrNull?.let { candidate ->
          VISITOR_DATA_REGEX.containsMatchIn(candidate)
        } ?: false
      }
      .jsonPrimitive
      .content
  }

  suspend fun accountInfo(): Result<AccountInfo> = runCatching {
    innerTube
      .accountMenu(WEB_REMIX)
      .body<AccountMenuResponse>()
      .actions[0]
      .openPopupAction
      .popup
      .multiPageMenuRenderer
      .header
      ?.activeAccountHeaderRenderer
      ?.toAccountInfo()!!
  }

  suspend fun feedback(tokens: List<String>): Result<Boolean> = runCatching {
    innerTube.feedback(WEB_REMIX, tokens).body<FeedbackResponse>().feedbackResponses.all {
      it.isProcessed
    }
  }

  /**
   * Add a song to library by fetching fresh feedback tokens from the next endpoint This is more
   * reliable than using cached tokens which might be stale
   */
  suspend fun addSongToLibrary(videoId: String): Result<Boolean> = runCatching {
    // Get fresh song data with menu tokens using next endpoint
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")

    val addToken = song.libraryAddToken ?: throw Exception("Add to library token not available")

    feedback(listOf(addToken)).getOrThrow()
  }

  /** Remove a song from library by fetching fresh feedback tokens from the next endpoint */
  suspend fun removeSongFromLibrary(videoId: String): Result<Boolean> = runCatching {
    // Get fresh song data with menu tokens using next endpoint
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")

    val removeToken =
      song.libraryRemoveToken ?: throw Exception("Remove from library token not available")

    feedback(listOf(removeToken)).getOrThrow()
  }

  /**
   * Toggle song library status - adds if not in library, removes if in library Uses fresh tokens
   * fetched from the API for reliability
   */
  suspend fun toggleSongLibrary(videoId: String, addToLibrary: Boolean): Result<Boolean> =
    runCatching {
      if (addToLibrary) {
        addSongToLibrary(videoId).getOrThrow()
      } else {
        removeSongFromLibrary(videoId).getOrThrow()
      }
    }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatching {
    return innerTube.getMediaInfo(videoId)
  }

  @JvmInline
  value class SearchFilter(val value: String) {
    companion object {
      val FILTER_SONG = SearchFilter("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_VIDEO = SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ALBUM = SearchFilter("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ARTIST = SearchFilter("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_FEATURED_PLAYLIST = SearchFilter("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
      val FILTER_COMMUNITY_PLAYLIST = SearchFilter("EgeKAQQoAEABagoQAxAEEAoQCRAF")
      val FILTER_PODCAST = SearchFilter("EgWKAQJQAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_EPISODE = SearchFilter("EgWKAQJIAWoKEAkQBRAKEAMQBA%3D%3D")
    }
  }

  @JvmInline
  value class LibraryFilter(val value: String) {
    companion object {
      val FILTER_RECENT_ACTIVITY =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCaEFCb0FZQg%3D%3D")
      val FILTER_RECENTLY_PLAYED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCUkFCb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_ALPHABETICAL =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBUkFBb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_RECENTLY_SAVED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D")
    }
  }

  const val MAX_GET_QUEUE_SIZE = 1000

  private val VISITOR_DATA_REGEX = Regex("^Cg[t|s]")

  fun getNewPipeStreamUrls(videoId: String): List<Pair<Int, String>> {
    return NewPipeExtractor.newPipePlayer(videoId)
  }

  suspend fun newPipePlayer(
    videoId: String,
    tempRes: PlayerResponse,
  ): PlayerResponse? {
    if (tempRes.playabilityStatus.status != "OK") {
      return null
    }

    val streamsList = getNewPipeStreamUrls(videoId)
    if (streamsList.isEmpty()) return null

    val decodedSigResponse =
      tempRes.copy(
        streamingData =
          tempRes.streamingData?.copy(
            formats =
              tempRes.streamingData.formats?.map { format ->
                format.copy(
                  url = streamsList.find { it.first == format.itag }?.second ?: format.url,
                )
              },
            adaptiveFormats =
              tempRes.streamingData.adaptiveFormats.map { adaptiveFormat ->
                adaptiveFormat.copy(
                  url =
                    streamsList.find { it.first == adaptiveFormat.itag }?.second
                      ?: adaptiveFormat.url,
                )
              },
          ),
      )

    val urlList =
      (decodedSigResponse.streamingData?.adaptiveFormats?.mapNotNull { it.url }?.toMutableList()
          ?: mutableListOf())
        .apply {
          decodedSigResponse.streamingData?.formats?.mapNotNull { it.url }?.let { addAll(it) }
        }

    return if (urlList.isNotEmpty()) {
      decodedSigResponse
    } else {
      null
    }
  }

  suspend fun comments(videoId: String): Result<Pair<List<CommentThreadRenderer>, String?>> =
    runCatching {
      val response =
        innerTube
          .next(YouTubeClient.WEB, videoId, null, null, null, null, null)
          .body<NextResponse>()

      // Find comment continuation token from engagementPanels (Primary location for YouTube
      // Music/some WEB videos)
      val commentsPanel =
        response.engagementPanels?.firstOrNull {
          it.engagementPanelSectionListRenderer?.panelIdentifier ==
            "engagement-panel-comments-section"
        }
      val tokenFromEngagementPanels =
        commentsPanel
          ?.engagementPanelSectionListRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull { it.itemSectionRenderer }
          ?.flatMap { it.contents.orEmpty() }
          ?.mapNotNull { it?.continuationItemRenderer }
          ?.firstOrNull()
          ?.continuationEndpoint
          ?.continuationCommand
          ?.token

      val contentList = response.contents.twoColumnWatchNextResults?.results?.results?.content

      // We MUST prioritize the standard WEB comment section tokenizer to unlock nested replies!
      // Engagement panels are tailored for YouTube Music which natively disables nested replies.
      val token =
        // Path 1: direct continuationItemRenderer in the content list
        contentList
          ?.mapNotNull { it?.continuationItemRenderer }
          ?.firstOrNull()
          ?.continuationEndpoint
          ?.continuationCommand
          ?.token
          // Path 2: fallback — inside an itemSectionRenderer's contents
          ?: contentList
            ?.mapNotNull { it?.itemSectionRenderer }
            ?.flatMap { it.contents.orEmpty() }
            ?.mapNotNull { it?.continuationItemRenderer }
            ?.firstOrNull()
            ?.continuationEndpoint
            ?.continuationCommand
            ?.token
          // Path 3: Fallback strictly to engagement panels only if WEB fails
          ?: tokenFromEngagementPanels
          ?: throw Exception("No comment continuation token found for videoId=$videoId")

      commentContinuation(token).getOrThrow()
    }

  suspend fun commentContinuation(
    continuationToken: String,
  ): Result<Pair<List<CommentThreadRenderer>, String?>> = runCatching {
    val response =
      innerTube
        .next(YouTubeClient.WEB, null, null, null, null, null, continuationToken)
        .body<CommentResponse>()
    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = endpoints.flatMap { endpoint ->
      endpoint.reloadContinuationItemsCommand?.continuationItems.orEmpty() +
        endpoint.appendContinuationItemsAction?.continuationItems.orEmpty()
    }

    // 1. Extract Legacy comments
    val legacyComments =
      continuationItems
        .mapNotNull { it.commentThreadRenderer }
        .filter {
          it.comment?.commentRenderer != null || it.commentViewModel?.commentViewModel != null
        }

    // Use a safe key extraction that prioritizes the renderer's ID, then the viewport ID, then
    // fallback to index
    val legacyCommentsMap = legacyComments.associateBy { thread ->
      thread.comment?.commentRenderer?.commentId
        ?: thread.commentViewModel?.commentViewModel?.commentId
        ?: "legacy-${thread.hashCode()}"
    }

    // 2. Extract Framework-based comments
    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()
    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val commentsFromFramework = mutations.mapNotNull { mutation ->
      mutation.payload?.commentEntityPayload?.let { payload ->
        val toolbarKey = payload.properties?.toolbarStateKey
        val surfaceKey = payload.properties?.toolbarSurfaceKey
        val toolbarState = toolbarMap[toolbarKey]
        val surface = surfaceMap[surfaceKey]
        val likeCount =
          payload.toolbar?.likeCountNotliked ?: surface?.toolbar?.likeCountNotliked ?: "0"
        val replyCount = payload.toolbar?.replyCount ?: surface?.toolbar?.replyCount ?: "0"

        val commentId = payload.properties?.commentId ?: "framework-${mutation.hashCode()}"
        val legacyMatch = legacyCommentsMap[commentId]

        CommentThreadRenderer(
          comment =
            CommentThreadRenderer.Comment(
              commentRenderer =
                com.music.innertube.models.comment.CommentRenderer(
                  authorText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = ApiText.clean(payload.author?.displayName ?: "Unknown"),
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  authorThumbnail =
                    com.music.innertube.models.Thumbnails(
                      thumbnails =
                        listOf(
                          com.music.innertube.models.Thumbnail(
                            url = payload.author?.avatarThumbnailUrl ?: "",
                            width = 0,
                            height = 0,
                          ),
                        ),
                    ),
                  contentText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = ApiText.clean(payload.properties?.content?.content ?: ""),
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  publishedTimeText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = payload.properties?.publishedTime ?: "",
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  commentId = commentId,
                  voteCount =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = likeCount,
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  voteStatus =
                    when (toolbarState?.likeState) {
                      "TOOLBAR_LIKE_STATE_LIKE" -> "UPVOTE"
                      "TOOLBAR_LIKE_STATE_INDIFFERENT" -> "INDIFFERENT"
                      else -> "INDIFFERENT"
                    },
                  replyCount = replyCount.toIntOrNull() ?: 0,
                ),
            ),
          replies = legacyMatch?.replies,
        )
      }
    }

    // 3. Extract Next Token (Exhaustive Search)
    val nextToken =
      continuationItems
        .mapNotNull { item ->
          item.continuationItemRenderer?.let { renderer ->
            renderer.continuationEndpoint?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.command?.let { null }
              ?: renderer.button?.buttonRenderer?.navigationEndpoint?.let { null }
          }
        }
        .firstOrNull()
        ?: endpoints
          .mapNotNull { endpoint ->
            endpoint.appendContinuationItemsAction?.continuationItems?.mapNotNull {
              it.continuationItemRenderer?.continuationEndpoint?.continuationCommand?.token
            }
          }
          .flatten()
          .firstOrNull()

    // Merge Legacy and Framework comments
    val frameworkCommentsMap = commentsFromFramework.associateBy {
      it.comment?.commentRenderer?.commentId
    }
    val allIds = (legacyCommentsMap.keys + frameworkCommentsMap.keys).filterNotNull().distinct()

    val comments =
      allIds
        .mapNotNull { id ->
          val legacy = legacyCommentsMap[id]
          val modern = frameworkCommentsMap[id]

          // Always prioritize the modern framework model because YouTube migrated text content
          // exclusively to it.
          // We've already injected `legacy.replies` into `modern` above.
          if (modern != null) {
            modern
          } else {
            legacy
          }
        }
        .distinctBy { it.comment?.commentRenderer?.commentId ?: it.hashCode() }

    Pair(comments, nextToken)
  }

  suspend fun commentReplies(
    replyToken: String,
  ): Result<Pair<List<com.music.innertube.models.comment.CommentRenderer>, String?>> = runCatching {
    val response =
      innerTube
        .next(YouTubeClient.WEB, null, null, null, null, null, replyToken)
        .body<CommentResponse>()

    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = endpoints.flatMap { endpoint ->
      endpoint.reloadContinuationItemsCommand?.continuationItems.orEmpty() +
        endpoint.appendContinuationItemsAction?.continuationItems.orEmpty()
    }

    // 1. Extract Legacy replies
    val legacyReplies = continuationItems.mapNotNull {
      it.commentRenderer ?: it.commentThreadRenderer?.comment?.commentRenderer
    }

    // 2. Extract Framework-based replies
    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()

    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val frameworkReplies = mutations.mapNotNull { mutation ->
      mutation.payload?.commentEntityPayload?.let { payload ->
        val toolbarKey = payload.properties?.toolbarStateKey
        val surfaceKey = payload.properties?.toolbarSurfaceKey
        val toolbarState = toolbarMap[toolbarKey]
        val surface = surfaceMap[surfaceKey]
        val likeCount =
          payload.toolbar?.likeCountNotliked ?: surface?.toolbar?.likeCountNotliked ?: "0"

        com.music.innertube.models.comment.CommentRenderer(
          authorText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = ApiText.clean(payload.author?.displayName ?: "Unknown"),
                    navigationEndpoint = null,
                  ),
                ),
            ),
          authorThumbnail =
            com.music.innertube.models.Thumbnails(
              thumbnails =
                listOf(
                  com.music.innertube.models.Thumbnail(
                    url = payload.author?.avatarThumbnailUrl ?: "",
                    width = 0,
                    height = 0,
                  ),
                ),
            ),
          contentText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = ApiText.clean(payload.properties?.content?.content ?: ""),
                    navigationEndpoint = null,
                  ),
                ),
            ),
          publishedTimeText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = payload.properties?.publishedTime ?: "",
                    navigationEndpoint = null,
                  ),
                ),
            ),
          commentId = payload.properties?.commentId ?: "reply-${mutation.hashCode()}",
          voteCount =
            com.music.innertube.models.Runs(
              runs =
                listOf(com.music.innertube.models.Run(text = likeCount, navigationEndpoint = null)),
            ),
          voteStatus =
            when (toolbarState?.likeState) {
              "TOOLBAR_LIKE_STATE_LIKE" -> "UPVOTE"
              "TOOLBAR_LIKE_STATE_INDIFFERENT" -> "INDIFFERENT"
              else -> "INDIFFERENT"
            },
        )
      }
    }

    val allRepliesMap = legacyReplies.associateBy { it.commentId }
    val allFrameworkRepliesMap = frameworkReplies.associateBy { it.commentId }
    val allIds = (allRepliesMap.keys + allFrameworkRepliesMap.keys).filterNotNull().distinct()

    val mergedReplies =
      allIds
        .mapNotNull { id ->
          val legacy = allRepliesMap[id]
          val modern = allFrameworkRepliesMap[id]

          if (legacy != null && modern != null) {
            legacy.copy(
              voteCount = modern.voteCount ?: legacy.voteCount,
              voteStatus = modern.voteStatus ?: legacy.voteStatus,
              replyCount = modern.replyCount ?: legacy.replyCount,
            )
          } else {
            modern ?: legacy
          }
        }
        .distinctBy { it.commentId ?: it.hashCode() }

    // 3. Extract Next Token (Exhaustive Search for Replies)
    val nextToken =
      continuationItems
        .mapNotNull { item ->
          item.continuationItemRenderer?.let { renderer ->
            renderer.continuationEndpoint?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.command?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.navigationEndpoint?.continuationCommand?.token
          }
        }
        .firstOrNull()
        ?: endpoints
          .mapNotNull { endpoint ->
            endpoint.appendContinuationItemsAction?.continuationItems?.mapNotNull {
              it.continuationItemRenderer?.continuationEndpoint?.continuationCommand?.token
            }
          }
          .flatten()
          .firstOrNull()

    Pair(mergedReplies, nextToken)
  }
}
