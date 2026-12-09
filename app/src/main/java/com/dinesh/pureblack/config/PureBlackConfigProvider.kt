package com.dinesh.pureblack.config

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle

/**
 * Read-only ContentProvider config bridge for Vector hooks on One UI 9 / Android 17.
 * Hooked apps query content://com.dinesh.pureblack.config/app/<packageName>
 * or call method "get_app_config" with arg=<packageName>.
 */
class PureBlackConfigProvider : ContentProvider() {

    private lateinit var repository: ConfigRepository

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        repository = ConfigRepository(ctx)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        if (uriMatcher.match(uri) != CODE_APP_CONFIG) return null
        val pkg = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: return null
        val cfg = repository.load()
        val mode = cfg.modeFor(pkg)

        return MatrixCursor(COLUMNS, 1).apply {
            addRow(arrayOf(mode.id, cfg.luminanceThreshold, cfg.saturationCap))
        }
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_GET_APP_CONFIG || arg.isNullOrBlank()) return null
        val cfg = repository.load()
        val mode = cfg.modeFor(arg)
        return Bundle(3).apply {
            putInt(COL_MODE, mode.id)
            putFloat(COL_LUMINANCE, cfg.luminanceThreshold)
            putFloat(COL_SATURATION, cfg.saturationCap)
        }
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.$AUTHORITY.app"

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("PureBlackConfigProvider is read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("PureBlackConfigProvider is read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("PureBlackConfigProvider is read-only")

    companion object {
        const val AUTHORITY = "com.dinesh.pureblack.config"
        val BASE_URI: Uri = Uri.parse("content://$AUTHORITY")

        const val METHOD_GET_APP_CONFIG = "get_app_config"
        const val COL_MODE = "mode"
        const val COL_LUMINANCE = "luminance_threshold"
        const val COL_SATURATION = "saturation_cap"

        private val COLUMNS = arrayOf(COL_MODE, COL_LUMINANCE, COL_SATURATION)
        private const val CODE_APP_CONFIG = 1

        private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "app/*", CODE_APP_CONFIG)
        }

        fun appUri(packageName: String): Uri =
            BASE_URI.buildUpon().appendPath("app").appendPath(packageName).build()
    }
}
