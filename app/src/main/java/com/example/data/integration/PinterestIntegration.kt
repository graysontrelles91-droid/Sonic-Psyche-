package com.example.data.integration

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.PinterestBoard
import com.example.data.model.PinterestDataSource
import com.example.data.model.PinterestPin
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class PinterestImportResult(
    val boards: List<PinterestBoard>,
    val pins: List<PinterestPin>
)

class PinterestIntegration(private val context: Context) {

    companion object {
        const val REDIRECT_URI = "sonicpsyche://pinterest-callback"
        private const val AUTH_URL = "https://www.pinterest.com/oauth/"
        private const val SCOPES = "boards:read,pins:read,user_accounts:read"
    }

    fun isClientConfigured(): Boolean {
        val id = BuildConfig.PINTEREST_CLIENT_ID
        return id.isNotBlank() && !id.startsWith("YOUR_")
    }

    fun launchOAuthFlow(): Result<Unit> {
        if (!isClientConfigured()) {
            return Result.failure(
                IllegalStateException(
                    "Pinterest OAuth Client ID is not configured yet. Note: Pinterest API v5 requires a registered app with confidential client secret exchange on a backend server (redirect URI: $REDIRECT_URI). Configure PINTEREST_CLIENT_ID in AI Studio Secrets, or import your Pinterest boards & pins via JSON/CSV or manual entry below."
                )
            )
        }
        val stateBytes = ByteArray(18).also { SecureRandom().nextBytes(it) }
        val state = Base64.encodeToString(stateBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val uri = Uri.parse(AUTH_URL).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.PINTEREST_CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("state", state)
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }
    }

    /**
     * Parses a user-exported Pinterest JSON or CSV archive into real PinterestBoard and PinterestPin records.
     * Supports JSON structure:
     *   { "boards": [{ "name": "...", "description": "...", "pins": [{ "title": "...", "description": "...", "imageUrl": "...", "color": "#..." }] }] }
     * or flat array of pins:
     *   [{ "board": "...", "title": "...", "description": "...", "image_url": "...", "dominant_color": "#..." }]
     * or CSV: board,title,description,image_url,color,tags
     */
    fun parseImportedArchive(rawText: String): Result<PinterestImportResult> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.isNotEmpty()) { "Imported Pinterest file is empty." }

        val boardsMap = linkedMapOf<String, PinterestBoard>()
        val pins = mutableListOf<PinterestPin>()

        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val boardsArray = root.optJSONArray("boards") ?: JSONArray()
            for (i in 0 until boardsArray.length()) {
                val b = boardsArray.getJSONObject(i)
                val bName = b.optString("name").trim().ifBlank { "Imported Board ${i + 1}" }
                val bDesc = b.optString("description").trim()
                val pinsArr = b.optJSONArray("pins") ?: JSONArray()
                val colors = mutableSetOf<String>()
                for (j in 0 until pinsArr.length()) {
                    val p = pinsArr.getJSONObject(j)
                    val color = p.optString("color").ifBlank { p.optString("dominant_color", "#21192A") }
                    if (color.startsWith("#")) colors.add(color)
                    val subjects = parseJsonStringList(p.optJSONArray("subjects"))
                    pins.add(
                        PinterestPin(
                            boardId = bName,
                            boardName = bName,
                            title = p.optString("title").ifBlank { "Untitled Pin" },
                            description = p.optString("description"),
                            dataSource = PinterestDataSource.IMPORTED.name,
                            imageUrl = p.optString("imageUrl").ifBlank { p.optString("image_url") },
                            dominantColor = color,
                            subjects = subjects,
                            aestheticCategory = p.optString("aesthetic").ifBlank { p.optString("category") }
                        )
                    )
                }
                boardsMap[bName] = PinterestBoard(
                    name = bName,
                    description = bDesc,
                    dataSource = PinterestDataSource.IMPORTED.name,
                    pinCount = pinsArr.length().toLong(),
                    coverImageUrl = b.optString("coverImageUrl"),
                    aestheticTags = parseJsonStringList(b.optJSONArray("tags")),
                    dominantColors = colors.take(6)
                )
            }
        } else if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val bName = p.optString("board").ifBlank { p.optString("board_name", "Imported Visual Archive") }
                val color = p.optString("dominant_color").ifBlank { p.optString("color", "#21192A") }
                pins.add(
                    PinterestPin(
                        boardId = bName,
                        boardName = bName,
                        title = p.optString("title").ifBlank { p.optString("note", "Pin ${i + 1}") },
                        description = p.optString("description").ifBlank { p.optString("note") },
                        dataSource = PinterestDataSource.IMPORTED.name,
                        imageUrl = p.optString("image_url").ifBlank { p.optString("imageUrl") },
                        dominantColor = color,
                        subjects = parseJsonStringList(p.optJSONArray("subjects")),
                        aestheticCategory = p.optString("aesthetic")
                    )
                )
                val existing = boardsMap[bName]
                boardsMap[bName] = PinterestBoard(
                    name = bName,
                    description = existing?.description ?: "Imported from Pinterest archive",
                    dataSource = PinterestDataSource.IMPORTED.name,
                    pinCount = (existing?.pinCount ?: 0L) + 1L,
                    dominantColors = ((existing?.dominantColors ?: emptyList()) + color).distinct().take(6)
                )
            }
        } else {
            // Simple CSV parsing: board,title,description,image_url,color
            val lines = trimmed.lines().filter { it.isNotBlank() }
            val startIndex = if (lines.firstOrNull()?.lowercase()?.contains("board") == true) 1 else 0
            for (i in startIndex until lines.size) {
                val cols = lines[i].split(",").map { it.trim().trim('"') }
                if (cols.size < 2) continue
                val bName = cols[0].ifBlank { "Imported CSV Board" }
                val title = cols[1].ifBlank { "Pin $i" }
                val desc = cols.getOrNull(2).orEmpty()
                val img = cols.getOrNull(3).orEmpty()
                val color = cols.getOrNull(4)?.takeIf { it.startsWith("#") } ?: "#21192A"
                pins.add(
                    PinterestPin(
                        boardId = bName,
                        boardName = bName,
                        title = title,
                        description = desc,
                        dataSource = PinterestDataSource.IMPORTED.name,
                        imageUrl = img,
                        dominantColor = color
                    )
                )
                val existing = boardsMap[bName]
                boardsMap[bName] = PinterestBoard(
                    name = bName,
                    description = existing?.description ?: "Imported from CSV archive",
                    dataSource = PinterestDataSource.IMPORTED.name,
                    pinCount = (existing?.pinCount ?: 0L) + 1L,
                    dominantColors = ((existing?.dominantColors ?: emptyList()) + color).distinct().take(6)
                )
            }
        }

        require(boardsMap.isNotEmpty() || pins.isNotEmpty()) {
            "Could not parse any boards or pins. Provide a Pinterest JSON export or CSV (board,title,description,image_url,color)."
        }

        PinterestImportResult(boards = boardsMap.values.toList(), pins = pins)
    }

    private fun parseJsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
