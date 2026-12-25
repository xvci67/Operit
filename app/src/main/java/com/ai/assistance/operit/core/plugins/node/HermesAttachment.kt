package com.ai.assistance.operit.core.plugins.node

/**
 * One user attachment carried alongside a prompt.
 *
 * [data] is the raw file content; the session client base64-encodes it for the
 * SDK `contentBlocks` image block. [path] is only kept so the UI can render a
 * preview of what the user attached.
 */
data class HermesAttachment(
    val path: String,
    val mimeType: String,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HermesAttachment) return false
        return path == other.path && mimeType == other.mimeType
    }

    override fun hashCode(): Int = 31 * path.hashCode() + mimeType.hashCode()
}
