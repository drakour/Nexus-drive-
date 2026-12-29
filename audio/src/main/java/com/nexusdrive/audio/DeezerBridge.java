package com.nexusdrive.audio;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

import java.util.List;

public class DeezerBridge extends NotificationListenerService {
    public static final class Snapshot {
        public final boolean accessGranted;
        public final boolean sessionAvailable;
        public final boolean playing;
        public final boolean canPlayPause;
        public final boolean canSkipPrevious;
        public final boolean canSkipNext;
        public final String title;
        public final String artist;
        public final Bitmap artwork;

        private Snapshot(boolean accessGranted, boolean sessionAvailable, boolean playing,
                         boolean canPlayPause, boolean canSkipPrevious, boolean canSkipNext,
                         String title, String artist, Bitmap artwork) {
            this.accessGranted = accessGranted;
            this.sessionAvailable = sessionAvailable;
            this.playing = playing;
            this.canPlayPause = canPlayPause;
            this.canSkipPrevious = canSkipPrevious;
            this.canSkipNext = canSkipNext;
            this.title = title;
            this.artist = artist;
            this.artwork = artwork;
        }
    }

    protected DeezerBridge() {
    }

    public static Snapshot read(Context context) {
        if (!hasNotificationAccess(context)) {
            return unavailable(false);
        }

        MediaSessionManager manager = (MediaSessionManager)
                context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (manager == null) {
            return unavailable(true);
        }
        try {
            List<MediaController> sessions = manager.getActiveSessions(
                    new ComponentName(context, NexusMediaListener.class));
            MediaController deezer = null;
            for (MediaController session : sessions) {
                if (session.getPackageName() != null
                        && session.getPackageName().toLowerCase(java.util.Locale.ROOT)
                        .contains("deezer")) {
                    if (deezer == null || isPlaying(session)) {
                        deezer = session;
                    }
                    if (isPlaying(session)) {
                        break;
                    }
                }
            }
            return deezer == null ? unavailable(true) : snapshot(deezer);
        } catch (SecurityException exception) {
            return unavailable(false);
        }
    }

    public static void playPause(Context context) {
        MediaController controller = activeDeezerController(context);
        if (controller == null) {
            return;
        }
        PlaybackState state = controller.getPlaybackState();
        if (state == null) {
            return;
        }
        long actions = state.getActions();
        if (state.getState() == PlaybackState.STATE_PLAYING
                && (actions & PlaybackState.ACTION_PAUSE) != 0) {
            controller.getTransportControls().pause();
        } else if (state.getState() != PlaybackState.STATE_PLAYING
                && (actions & PlaybackState.ACTION_PLAY) != 0) {
            controller.getTransportControls().play();
        }
    }

    public static void skipPrevious(Context context) {
        MediaController controller = activeDeezerController(context);
        if (supports(controller, PlaybackState.ACTION_SKIP_TO_PREVIOUS)) {
            controller.getTransportControls().skipToPrevious();
        }
    }

    public static void skipNext(Context context) {
        MediaController controller = activeDeezerController(context);
        if (supports(controller, PlaybackState.ACTION_SKIP_TO_NEXT)) {
            controller.getTransportControls().skipToNext();
        }
    }

    public static boolean hasNotificationAccess(Context context) {
        String enabledListeners = Settings.Secure.getString(
                context.getContentResolver(), "enabled_notification_listeners");
        String component = new ComponentName(context, NexusMediaListener.class)
                .flattenToString();
        return enabledListeners != null && enabledListeners.contains(component);
    }

    private static MediaController activeDeezerController(Context context) {
        if (!hasNotificationAccess(context)) {
            return null;
        }
        MediaSessionManager manager = (MediaSessionManager)
                context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (manager == null) {
            return null;
        }
        try {
            List<MediaController> sessions = manager.getActiveSessions(
                    new ComponentName(context, NexusMediaListener.class));
            MediaController firstMatch = null;
            for (MediaController session : sessions) {
                if (session.getPackageName() != null
                        && session.getPackageName().toLowerCase(java.util.Locale.ROOT)
                        .contains("deezer")) {
                    if (firstMatch == null) {
                        firstMatch = session;
                    }
                    if (isPlaying(session)) {
                        return session;
                    }
                }
            }
            return firstMatch;
        } catch (SecurityException exception) {
            return null;
        }
    }

    private static Snapshot snapshot(MediaController controller) {
        PlaybackState state = controller.getPlaybackState();
        long actions = state == null ? 0 : state.getActions();
        MediaMetadata metadata = controller.getMetadata();
        CharSequence title = metadata == null ? null
                : metadata.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence artist = metadata == null ? null
                : metadata.getText(MediaMetadata.METADATA_KEY_ARTIST);
        Bitmap artwork = null;
        if (metadata != null) {
            artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (artwork == null) {
                artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            }
        }
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        boolean canPlayPause = playing
                ? (actions & PlaybackState.ACTION_PAUSE) != 0
                : (actions & PlaybackState.ACTION_PLAY) != 0;
        return new Snapshot(true, true,
                playing,
                canPlayPause,
                (actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0,
                (actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0,
                title == null ? "Titre indisponible" : title.toString(),
                artist == null ? "Artiste indisponible" : artist.toString(),
                artwork);
    }

    private static boolean isPlaying(MediaController controller) {
        PlaybackState state = controller.getPlaybackState();
        return state != null && state.getState() == PlaybackState.STATE_PLAYING;
    }

    private static boolean supports(MediaController controller, long action) {
        if (controller == null) {
            return false;
        }
        PlaybackState state = controller.getPlaybackState();
        return state != null && (state.getActions() & action) != 0;
    }

    private static Snapshot unavailable(boolean accessGranted) {
        return new Snapshot(accessGranted, false, false, false, false, false,
                "Aucune musique détectée",
                accessGranted ? "Deezer non détecté" : "Autorisez l'accès aux notifications",
                null);
    }
}
