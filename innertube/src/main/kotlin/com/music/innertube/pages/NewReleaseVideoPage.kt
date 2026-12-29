package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Artist
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.SongItem
import com.music.innertube.models.oddElements

/** Items of YouTube Music's "New music videos" feed, shown in New Releases as songs. */
object NewReleaseVideoPage {
  private const val MUSIC_VIDEO_TYPE_PODCAST_EPISODE = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"

  fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): SongItem? {
    val videoId =
      renderer.navigationEndpoint.watchEndpoint?.videoId
        ?: renderer.thumbnailOverlay
          ?.musicItemThumbnailOverlayRenderer
          ?.content
          ?.musicPlayButtonRenderer
          ?.playNavigationEndpoint
          ?.watchEndpoint
          ?.videoId
        ?: return null
    val musicVideoType = renderer.musicVideoType
    if (musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE) return null
    val subtitleRuns = renderer.subtitle?.runs?.oddElements().orEmpty()
    val artistRuns =
      subtitleRuns.filter { run ->
        val browse = run.navigationEndpoint?.browseEndpoint
        browse?.browseId?.startsWith("UC") == true ||
          browse?.browseEndpointContextSupportedConfigs
            ?.browseEndpointContextMusicConfig
            ?.pageType == "MUSIC_PAGE_TYPE_ARTIST"
      }
    val artists =
      (artistRuns.takeIf { it.isNotEmpty() } ?: subtitleRuns.take(1)).map { run ->
        Artist(
          name = ApiText.clean(run.text),
          id = run.navigationEndpoint?.browseEndpoint?.browseId,
        )
      }
    return SongItem(
      id = videoId,
      title = renderer.title.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: return null,
      artists = artists,
      duration = null,
      musicVideoType = musicVideoType,
      thumbnail =
        renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
      explicit =
        renderer.subtitleBadges?.any {
          it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
        } == true,
      endpoint = renderer.navigationEndpoint.watchEndpoint,
    )
  }
}
