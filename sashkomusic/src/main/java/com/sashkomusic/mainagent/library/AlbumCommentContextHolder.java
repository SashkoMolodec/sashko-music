package com.sashkomusic.mainagent.library;

import com.sashkomusic.events.ChatHardResetEvent;
import com.sashkomusic.mainagent.bot.state.ChatStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * "Type the album comment now" — a one-shot prompt opened by 💬 on the /npalbum card.
 * It must never outlive the moment: it expires after {@link CommentInputTtl#TTL} and is dropped
 * on the next button press or slash command (see {@link AlbumCommentOngoingFlow#onOtherInteraction}),
 * otherwise an unrelated message typed later ("шо грає 🎵") lands in every track of the album.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AlbumCommentContextHolder {

    private static final String FLOW_KEY = "np_album_comment";

    private final ChatStateStore store;

    public void set(String conversationId, Long releaseId) {
        store.put(conversationId, FLOW_KEY, new AlbumCommentContext(releaseId, false, System.currentTimeMillis()));
    }

    public void setReplaceMode(String conversationId, Long releaseId) {
        store.put(conversationId, FLOW_KEY, new AlbumCommentContext(releaseId, true, System.currentTimeMillis()));
    }

    /** Pending prompt, or empty once it expired (an expired row is removed on the way). */
    public Optional<AlbumCommentContext> get(String conversationId) {
        Optional<AlbumCommentContext> ctx = store.get(conversationId, FLOW_KEY, AlbumCommentContext.class);
        if (ctx.isPresent() && CommentInputTtl.isExpired(ctx.get().requestedAtMillis())) {
            log.info("Album comment prompt for release {} in {} expired — dropping it",
                    ctx.get().releaseId(), conversationId);
            clear(conversationId);
            return Optional.empty();
        }
        return ctx;
    }

    public void clear(String conversationId) {
        store.remove(conversationId, FLOW_KEY);
    }

    @EventListener
    public void onHardReset(ChatHardResetEvent event) {
        clear(event.conversationId());
    }

    /** {@code requestedAtMillis} is 0 for rows written before it existed — those count as expired. */
    public record AlbumCommentContext(Long releaseId, boolean replaceMode, long requestedAtMillis) {}
}
