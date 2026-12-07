package com.vangeaux.lagrange

import org.json.JSONObject

internal data class NativeServerCapabilities(
    val productName: String?,
    val version: String?,
    val features: Set<String>,
    val permissions: Set<String>
) {
    fun permits(permission: String): Boolean = "*" in permissions || permission in permissions
    val requestAccess: Boolean get() = permits("book_request_access")
    val pairRequests: Boolean get() = "book-request-pairs" in features
    val boundedSearch: Boolean get() = "metadata-search-results-per-provider" in features
    val verificationStatus: Boolean get() = permits("manage_libraries") || permits("manage_app_settings")
    val verificationControls: Boolean get() = permits("manage_libraries")
    val verificationReview: Boolean get() = permits("library_download") || permits("library_edit_metadata")
    val verificationEdit: Boolean get() = permits("library_edit_metadata")
    val metadataHealth: Boolean get() = permits("library_edit_metadata") && "tomeward-metadata-health" in features
    val chapterAssist: Boolean get() = permits("library_edit_metadata") && "tomeward-chapter-assist" in features
    val tools: List<NativeTool> get() = NativeTool.entries.filter {
        val feature = when (it) {
            NativeTool.VERIFICATION -> "tomeward-content-verification"
            NativeTool.CHAPTERS -> "tomeward-chapter-health"
            NativeTool.INTEGRITY -> "tomeward-library-integrity"
        }
        if (productName == "TomeWard" && features.any { it.startsWith("tomeward-") } && feature !in features) {
            return@filter false
        }
        when (it) {
            NativeTool.VERIFICATION -> verificationStatus || verificationReview
            NativeTool.CHAPTERS -> permits("library_edit_metadata")
            NativeTool.INTEGRITY -> permits("library_delete_books")
        }
    }
    companion object {
        fun parse(info: JSONObject, account: JSONObject): NativeServerCapabilities {
            fun values(obj: JSONObject, key: String): Set<String> {
                val array = obj.optJSONArray(key) ?: return emptySet()
                return (0 until array.length()).mapNotNull { index ->
                    if (array.isNull(index)) null else array.optString(index).takeIf { it.isNotBlank() }
                }.toSet()
            }
            return NativeServerCapabilities(
                info.optString("productName").takeIf { !info.isNull("productName") && it.isNotBlank() },
                info.optString("version").takeIf { !info.isNull("version") && it.isNotBlank() },
                values(info, "features"), values(account, "permissions")
            )
        }
    }
}
