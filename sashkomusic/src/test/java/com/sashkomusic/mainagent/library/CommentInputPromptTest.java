package com.sashkomusic.mainagent.library;

import com.sashkomusic.api.dto.TrackDto;
import com.sashkomusic.mainagent.bot.ConversationContext;
import com.sashkomusic.mainagent.bot.state.InMemoryChatStateStore;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * A "type your comment now" prompt (album 💬 / track 💬) must not outlive the moment: a stale one
 * turned a later "шо грає 🎵" into a comment on every track of an album pressed 20 minutes earlier.
 */
class CommentInputPromptTest {

    private static final ConversationContext CTX = ConversationContext.dm(7L);
    private static final String CONV = CTX.conversationId();
    private static final TrackDto TRACK = TrackDto.of(42L, "/x.flac", "untrue", "burial", null, null, null, null);

    private final InMemoryChatStateStore store = new InMemoryChatStateStore();
    private final AlbumCommentContextHolder albumHolder = new AlbumCommentContextHolder(store);
    private final DjTagContextHolder trackHolder = new DjTagContextHolder(store);
    private final AlbumCommentOngoingFlow albumFlow =
            new AlbumCommentOngoingFlow(albumHolder, mock(NowPlayingAlbumFlowService.class));
    private final CommentInputOngoingFlow trackFlow =
            new CommentInputOngoingFlow(new DjTagFlowService(e -> {}, trackHolder));

    @Test
    void fresh_album_prompt_applies() {
        albumHolder.set(CONV, 214L);

        assertThat(albumFlow.appliesTo(CTX)).isTrue();
    }

    @Test
    void album_prompt_expires() {
        long stale = System.currentTimeMillis() - CommentInputTtl.TTL.toMillis() - 1_000;
        store.put(CONV, "np_album_comment", new AlbumCommentContextHolder.AlbumCommentContext(214L, false, stale));

        assertThat(albumFlow.appliesTo(CTX)).isFalse();
        assertThat(store.get(CONV, "np_album_comment", AlbumCommentContextHolder.AlbumCommentContext.class)).isEmpty();
    }

    @Test
    void album_prompt_written_before_the_timestamp_existed_counts_as_expired() {
        store.put(CONV, "np_album_comment", java.util.Map.of("releaseId", 214, "replaceMode", false));

        assertThat(albumFlow.appliesTo(CTX)).isFalse();
    }

    @Test
    void any_other_button_or_command_drops_the_album_prompt() {
        albumHolder.set(CONV, 214L);

        albumFlow.onOtherInteraction(CTX);

        assertThat(albumFlow.appliesTo(CTX)).isFalse();
    }

    @Test
    void track_prompt_expires_but_keeps_the_track() {
        long stale = System.currentTimeMillis() - CommentInputTtl.TTL.toMillis() - 1_000;
        store.put(CONV, "dj_tag", new DjTagContextHolder.DjTagContext(TRACK, "nd1", true, false, stale));

        assertThat(trackFlow.appliesTo(CTX)).isFalse();
        assertThat(trackHolder.getContext(CONV).trackId()).isEqualTo(42L);
    }

    @Test
    void any_other_button_or_command_drops_the_track_prompt_but_keeps_the_track() {
        trackHolder.setTrackContext(CONV, TRACK, "nd1", false);
        trackHolder.activateCommentMode(CONV);
        assertThat(trackFlow.appliesTo(CTX)).isTrue();

        trackFlow.onOtherInteraction(CTX);

        assertThat(trackFlow.appliesTo(CTX)).isFalse();
        assertThat(trackHolder.getContext(CONV).trackId()).isEqualTo(42L);
    }
}
