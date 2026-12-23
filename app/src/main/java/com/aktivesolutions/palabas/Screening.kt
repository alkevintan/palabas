package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.drive.Video
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** One request to play a video. The same video asked for twice gets two ids, so it starts again. */
data class Showing(val id: Long, val video: Video)

data class Programme(val now: Showing? = null, val next: List<Showing> = emptyList())

/** What is on and what follows. Phones and the remote both change it, from different threads. */
class Screening {
    private val state = MutableStateFlow(Programme())
    val programme: StateFlow<Programme> = state
    private val ids = java.util.concurrent.atomic.AtomicLong()

    private fun showings(videos: List<Video>) = videos.map { Showing(ids.incrementAndGet(), it) }

    /** Starts the first video now and puts the rest ahead of what was already waiting. */
    fun play(videos: List<Video>) {
        if (videos.isEmpty()) return
        val added = showings(videos)
        state.update { Programme(added.first(), added.drop(1) + it.next) }
    }

    /** Adds to the end. With nothing on screen, the first in line starts. */
    fun enqueue(videos: List<Video>) {
        if (videos.isEmpty()) return
        val added = showings(videos)
        state.update {
            val next = it.next + added
            if (it.now == null) Programme(next.first(), next.drop(1)) else it.copy(next = next)
        }
    }

    /** Moves on from [from]. Ignored when something else has started since. */
    fun advance(from: Showing?) = state.update {
        if (it.now?.id != from?.id) it else Programme(it.next.firstOrNull(), it.next.drop(1))
    }

    /** Back to the QR code. Whatever was waiting stays in line. */
    fun stop() = state.update { it.copy(now = null) }
}
