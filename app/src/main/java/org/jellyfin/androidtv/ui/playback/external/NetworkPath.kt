package org.jellyfin.androidtv.ui.playback.external

import android.net.Uri

private val networkSchemes = arrayOf("smb", "nfs")

/**
 * Convert the path of a media source as reported by the server to a URI an external player can open directly.
 *
 * Supported, in this order:
 * - Mapping rules (see [parsePathMap]), for example `Z:\=smb://nas/share` for a library on a mapped drive.
 * - Paths that already are a network URI (smb://, nfs://).
 * - UNC paths (\host\share\file).
 *
 * @param pathMap Rules in the form `prefix=target`, separated by `;`. The first matching prefix (case-insensitive) wins.
 * @return the URI, or null when the path cannot be converted.
 */
fun String.toNetworkPathUri(pathMap: String = ""): Uri? {
	val path = trim()

	// Mapping rules
	val normalized = path.replace('\\', '/')
	for ((prefix, target) in parsePathMap(pathMap)) {
		if (!normalized.startsWith(prefix, ignoreCase = true)) continue

		// Do not match half of a folder name: "Z:/mov" must not match "Z:/movies"
		val rest = normalized.substring(prefix.length)
		if (rest.isNotEmpty() && !prefix.endsWith('/') && !rest.startsWith('/')) continue

		val targetScheme = target.substringBefore("://").lowercase()
		val targetParts = target.substringAfter("://").split('/').filter { it.isNotEmpty() }
		if (targetScheme !in networkSchemes || targetParts.isEmpty()) continue

		val restSegments = rest.split('/').filter { it.isNotEmpty() }
		if (restSegments.isEmpty()) continue
		return buildUri(targetScheme, targetParts.first(), targetParts.drop(1) + restSegments)
	}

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

/**
 * Parse mapping rules in the form `prefix=target;prefix=target`. Backslashes in the prefix are normalized to forward slashes.
 */
fun parsePathMap(pathMap: String): List<Pair<String, String>> = pathMap
	.split(';', '\n')
	.mapNotNull { rule ->
		val prefix = rule.substringBefore('=', missingDelimiterValue = "").trim().replace('\\', '/')
		val target = rule.substringAfter('=', missingDelimiterValue = "").trim()
		if (prefix.isEmpty() || target.isEmpty()) null else prefix to target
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
