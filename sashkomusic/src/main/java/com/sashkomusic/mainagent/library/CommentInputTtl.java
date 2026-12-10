package com.sashkomusic.mainagent.library;

import java.time.Duration;

/** How long a "type your comment now" prompt (track 💬 or album 💬) waits for the text. */
final class CommentInputTtl {

    static final Duration TTL = Duration.ofMinutes(10);

    private CommentInputTtl() {}

    static boolean isExpired(long requestedAtMillis) {
        return System.currentTimeMillis() - requestedAtMillis > TTL.toMillis();
    }
}
