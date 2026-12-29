package com.nexusdrive.audio;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;

import java.util.List;

public final class MediaSessionBridge {
    private MediaSessionBridge() {}

    public static MediaController activeController(Context context) {
        MediaSessionManager manager =
                (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        try {
            List<MediaController> sessions = manager.getActiveSessions(
                    new ComponentName(context, NexusMediaListener.class));
            for (MediaController controller : sessions) {
                PlaybackState state = controller.getPlaybackState();
                if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
                    return controller;
                }
            }
            return sessions.isEmpty() ? null : sessions.get(0);
        } catch (SecurityException exception) {
            return null;
        }
    }

    public static String currentTrack(Context context) {
        MediaController controller = activeController(context);
        if (controller == null) {
            return null;
        }
        MediaMetadata metadata = controller.getMetadata();
        if (metadata == null) {
            return null;
        }
        CharSequence title = metadata.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence artist = metadata.getText(MediaMetadata.METADATA_KEY_ARTIST);
        if (title == null) {
            return null;
        }
        return artist == null ? title.toString() : title + "\n" + artist;
    }

    public static void playPause(Context context) {
        MediaController controller = activeController(context);
        if (controller == null) {
            return;
        }
        PlaybackState state = controller.getPlaybackState();
        if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
            controller.getTransportControls().pause();
        } else {
            controller.getTransportControls().play();
        }
    }

    public static void skipToNext(Context context) {
        MediaController controller = activeController(context);
        if (controller != null) {
            controller.getTransportControls().skipToNext();
        }
    }

    public static void skipToPrevious(Context context) {
        MediaController controller = activeController(context);
        if (controller != null) {
            controller.getTransportControls().skipToPrevious();
        }
    }
}
