package com.nuvio.tv.updater

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.api.GitHubReleaseApi
import com.nuvio.tv.updater.model.AppUpdate
import javax.inject.Inject
import javax.inject.Singleton

internal class NoEligibleUpdateException(channel: UpdateChannel) :
    IllegalStateException("No compatible APK release found for ${channel.storedValue} channel")

@Singleton
class UpdateRepository @Inject constructor(
    private val gitHubReleaseApi: GitHubReleaseApi
) {

    suspend fun getLatestUpdate(channel: UpdateChannel): Result<AppUpdate> {
        return runCatching {
            val owner = BuildConfig.GITHUB_OWNER
            val repo = BuildConfig.GITHUB_REPO

            // Noble fork (5 Dec): read the small version.json each release publishes, from the releases/latest/download
            // link. That's a plain download, not GitHub's API, so it has no hourly limit (the API's 60 an hour for one
            // home connection is the likely cause of the "GitHub API error: 403" Nabil saw). The API stays as a fallback.
            val manifest = latestFromManifest(owner, repo)
            val releases = manifest?.let(::listOf) ?: when (channel) {
                UpdateChannel.STABLE -> {
                    val response = gitHubReleaseApi.getLatestRelease(owner = owner, repo = repo)
                    // No stable release published yet (only pre-releases): GitHub has no "latest" to give.
                    if (response.code() == 404) throw NoEligibleUpdateException(channel)
                    if (!response.isSuccessful) {
                        error("GitHub API error: ${response.code()}")
                    }
                    listOf(response.body() ?: error("Empty GitHub release response"))
                }
                UpdateChannel.BETA -> {
                    val response = gitHubReleaseApi.getReleases(owner = owner, repo = repo)
                    if (!response.isSuccessful) {
                        error("GitHub API error: ${response.code()}")
                    }
                    response.body() ?: error("Empty GitHub release response")
                }
            }
            val releaseWithAsset = ReleaseSelector
                // The version file only ever names this fork's latest build, so it isn't filtered by channel.
                .eligibleReleases(releases, if (manifest != null) UpdateChannel.BETA else channel)
                .firstNotNullOfOrNull { release ->
                    AbiSelector.chooseBestApkAsset(release.assets)?.let { asset ->
                        release to asset
                    }
                }
                ?: throw NoEligibleUpdateException(channel)
            val (dto, asset) = releaseWithAsset

            val tag = dto.tagName?.takeIf { it.isNotBlank() }
                ?: dto.name?.takeIf { it.isNotBlank() }
                ?: error("Release has no tag/name")

            AppUpdate(
                tag = tag,
                title = dto.name?.takeIf { it.isNotBlank() } ?: tag,
                notes = dto.body.orEmpty(),
                releaseUrl = dto.htmlUrl,
                assetName = asset.name,
                assetUrl = asset.browserDownloadUrl,
                assetSizeBytes = asset.size
            )
        }
    }

    private suspend fun latestFromManifest(owner: String, repo: String): com.nuvio.tv.data.remote.dto.GitHubReleaseDto? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val url = java.net.URL("https://github.com/$owner/$repo/releases/latest/download/version.json")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("User-Agent", "Mosaic-TV-updater")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val json = org.json.JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    val tag = json.optString("tag").takeIf { it.isNotBlank() } ?: return@runCatching null
                    val assetsJson = json.optJSONArray("assets") ?: return@runCatching null
                    val assets = (0 until assetsJson.length()).mapNotNull { i ->
                        val a = assetsJson.optJSONObject(i) ?: return@mapNotNull null
                        val name = a.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        com.nuvio.tv.data.remote.dto.GitHubAssetDto(
                            name = name,
                            browserDownloadUrl = "https://github.com/$owner/$repo/releases/download/$tag/$name",
                            size = a.optLong("size", -1L).takeIf { it > 0 },
                            contentType = "application/vnd.android.package-archive"
                        )
                    }
                    if (assets.isEmpty()) return@runCatching null
                    com.nuvio.tv.data.remote.dto.GitHubReleaseDto(
                        tagName = tag,
                        name = tag,
                        body = json.optString("notes"),
                        htmlUrl = "https://github.com/$owner/$repo/releases/tag/$tag",
                        assets = assets
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
}
