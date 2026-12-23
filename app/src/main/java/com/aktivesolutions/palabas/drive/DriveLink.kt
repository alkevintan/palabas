package com.aktivesolutions.palabas.drive

/** What a pasted piece of text turned out to be. */
sealed interface DriveLink {
    data class File(val id: String, val resourceKey: String? = null) : DriveLink
    data object Folder : DriveLink
    /** A Google Doc, Sheet, Slides or Form. */
    data object Document : DriveLink
    data object NotDrive : DriveLink

    companion object {
        private val ID = Regex("[A-Za-z0-9_-]{10,}")
        private val FILE_PATH = Regex("/file/(?:u/\\d+/)?d/([A-Za-z0-9_-]{10,})")
        private val HOSTS = setOf("drive.google.com", "docs.google.com", "drive.usercontent.google.com")

        /** Splits pasted text into its links. Text with no link in it comes back whole, so it can be reported. */
        fun split(text: String): List<String> {
            val words = text.split(Regex("[\\s,<>\"]+")).filter { it.isNotBlank() }
            val links = words.filter { "://" in it || it.startsWith("drive.google.com/") || it.startsWith("docs.google.com/") }
            return links.distinct().ifEmpty { listOfNotNull(text.trim().ifEmpty { null }) }
        }

        fun parse(link: String): DriveLink {
            val rest = link.trim().substringAfter("://")
            val host = rest.substringBefore('/').substringBefore('?').substringBefore(':').lowercase()
            if (host !in HOSTS) return NotDrive
            val beforeQuery = rest.substringBefore('#').substringBefore('?')
            val path = beforeQuery.substring(minOf(beforeQuery.length, rest.substringBefore('/').length))
            val query = rest.substringBefore('#').substringAfter('?', "").split('&')
                .filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }

            if ("/folders/" in path || path.startsWith("/embeddedfolderview")) return Folder
            if (Regex("^/(document|spreadsheets|presentation|forms)/").containsMatchIn(path)) return Document
            val id = FILE_PATH.find(path)?.groupValues?.get(1)
                ?: query["id"]?.takeIf { ID.matches(it) }
                ?: return NotDrive
            return File(id, query["resourcekey"]?.takeIf { Regex("[A-Za-z0-9_-]+").matches(it) })
        }
    }
}
