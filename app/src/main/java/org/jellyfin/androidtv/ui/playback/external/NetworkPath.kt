package org.jellyfin.androidtv.ui.playback.external

import android.net.Uri

private val networkSchemes = arrayOf("smb", "nfs")

/**
 * Convert the path of a media source as reported by the server to a URI an external player can open directly.
 * Supports UNC paths (\\host\share\file) and paths that already are a network URI (smb://, nfs://).
 *
 * @return the URI, or null when the path is not a network path.
 */
fun String.toNetworkPathUri(): Uri? {
	val path = trim()

	// Already a network URI
	val scheme = path.substringBefore("://", missingDelimiterValue = "").lowercase()
	if (scheme in networkSchemes) {
		val (authority, segments) = path.substringAfter("://").splitAuthority('/') ?: return null
		return buildUri(scheme, authority, segments.map(Uri::decode))
	}

	// UNC path
	if (path.startsWith("\\\\")) {
		val (authority, segments) = path.removePrefix("\\\\").replace('\\', '/').splitAuthority('/') ?: return null
		return buildUri("smb", authority, segments)
	}

	return null
}

private fun String.splitAuthority(delimiter: Char): Pair<String, List<String>>? {
	val parts = split(delimiter).filter { it.isNotEmpty() }
	// Need at least a host, a share and a file
	if (parts.size < 3) return null
	return parts.first() to parts.drop(1)
}

private fun buildUri(scheme: String, authority: String, segments: List<String>): Uri = Uri.Builder()
	.scheme(scheme)
	.encodedAuthority(authority)
	.apply { segments.forEach { segment -> appendPath(segment) } }
	.build()
