package sh.rikka.probe;

import android.app.Activity;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.VideoView;

/** Plays a tone and a film, and tells the log what becomes of them. */
public final class MediaActivity extends Activity {
    private static final int RATE = 44100;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        Button tone = new Button(this);
        tone.setText("Tone");
        tone.setOnClickListener(view -> new Thread(MediaActivity::beep).start());
        VideoView film = new VideoView(this);
        film.setOnPreparedListener(player -> {
            Log.i("Probe", "film is " + player.getVideoWidth() + "x" + player.getVideoHeight());
            player.start();
        });
        film.setOnCompletionListener(player -> Log.i("Probe", "film played to its end"));
        film.setOnErrorListener((player, what, extra) -> {
            Log.e("Probe", "film failed with " + what + " and " + extra);
            return true;
        });
        column.addView(tone);
        column.addView(film, new LinearLayout.LayoutParams(320, 240));
        setContentView(column);
        int clip = getResources().getIdentifier("clip", "raw", getPackageName());
        film.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + clip));
    }

    private static void beep() {
        short[] samples = new short[RATE / 2];
        for (int at = 0; at < samples.length; at++) {
            samples[at] = (short) (Math.sin(at * 2 * Math.PI * 440 / RATE) * 8000);
        }
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .build();
        track.play();
        int written = track.write(samples, 0, samples.length);
        track.stop();
        while (track.getPlaybackHeadPosition() < written) {
            try {
                Thread.sleep(20);
            } catch (InterruptedException interrupted) {
                break;
            }
        }
        Log.i("Probe", "tone of " + written + " samples played to " + track.getPlaybackHeadPosition());
        track.release();
    }
}
