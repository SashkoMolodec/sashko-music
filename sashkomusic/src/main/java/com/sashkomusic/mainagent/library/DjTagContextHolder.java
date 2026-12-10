package com.sashkomusic.mainagent.library;

import com.sashkomusic.api.dto.TrackDto;
import com.sashkomusic.events.ChatHardResetEvent;
import com.sashkomusic.mainagent.bot.state.ChatStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class DjTagContextHolder {

    private static final String FLOW_KEY = "dj_tag";

    private final ChatStateStore store;

    public void setTrackContext(String conversationId, TrackDto track, String navidromeId, boolean waitingForComment) {
        store.put(conversationId, FLOW_KEY, new DjTagContext(track, navidromeId, waitingForComment, false, now()));
        log.debug("Set track context for conversation {}, track {}, waitingForComment={}",
                conversationId, track.id(), waitingForComment);
    }

    public void activateCommentMode(String conversationId) {
        DjTagContext existing = getContext(conversationId);
        if (existing != null) {
            store.put(conversationId, FLOW_KEY,
                    new DjTagContext(existing.track, existing.navidromeId, true, false, now()));
            log.debug("Activated comment mode for conversation {}, track {}", conversationId, existing.track.id());
        } else {
            log.warn("Cannot activate comment mode for conversation {} - no track context", conversationId);
        }
    }

    public void activateReplaceMode(String conversationId) {
        DjTagContext existing = getContext(conversationId);
        if (existing != null) {
            store.put(conversationId, FLOW_KEY,
                    new DjTagContext(existing.track, existing.navidromeId, true, true, now()));
            log.debug("Activated replace mode for conversation {}, track {}", conversationId, existing.track.id());
        } else {
            log.warn("Cannot activate replace mode for conversation {} - no track context", conversationId);
        }
    }

    public void deactivateCommentMode(String conversationId) {
        DjTagContext existing = getContext(conversationId);
        if (existing != null && existing.waitingForComment) {
            store.put(conversationId, FLOW_KEY,
                    new DjTagContext(existing.track, existing.navidromeId, false, false, existing.commentRequestedAtMillis));
        }
    }

    public boolean isWaitingForComment(String conversationId) {
        DjTagContext ctx = getContext(conversationId);
        if (ctx == null || !ctx.waitingForComment) return false;
        if (CommentInputTtl.isExpired(ctx.commentRequestedAtMillis)) {
            log.info("Track comment prompt for track {} in {} expired — dropping it", ctx.trackId(), conversationId);
            deactivateCommentMode(conversationId);
            return false;
        }
        return true;
    }

    public DjTagContext getContext(String conversationId) {
        return store.get(conversationId, FLOW_KEY, DjTagContext.class).orElse(null);
    }

    public void clearContext(String conversationId) {
        store.remove(conversationId, FLOW_KEY);
        log.debug("Cleared context for conversation {}", conversationId);
    }

    public void clearAllContexts() {
        int removed = store.clearAll(FLOW_KEY);
        log.info("Cleared {} DJ tag contexts", removed);
    }

    @EventListener
    public void onHardReset(ChatHardResetEvent event) {
        clearContext(event.conversationId());
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    /**
     * {@code commentRequestedAtMillis} — when the "type your comment" prompt opened; the prompt expires
     * after {@link CommentInputTtl#TTL}. 0 for rows written before it existed — those count as expired.
     */
    public record DjTagContext(TrackDto track, String navidromeId, boolean waitingForComment, boolean replaceMode,
                               long commentRequestedAtMillis) {
        public Long trackId() {
            return track.id();
        }
    }
}
