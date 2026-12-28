package sh.rikka.probe;

import android.Manifest;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** Has others do things for this app, one button each. */
public final class ErrandsActivity extends Activity {
    static final String ACCOUNTS = "sh.rikka.probe.account";
    static final String AUTHORITY = "sh.rikka.probe.data";
    private static final int TREE = 1;
    private static final int NEW_FILE = 2;
    private static final int FILE = 3;
    private static final int CHOICE = 4;
    private static final int INSTALL = 5;
    private TextView text;
    private LinearLayout column;

    static void log(String line) {
        Log.i("Probe", line);
    }

    private void say(String line) {
        log(line);
        runOnUiThread(() -> text.setText(line));
    }

    private void add(String label, Runnable act) {
        Button button = new Button(this);
        button.setText(label);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setOnClickListener(view -> {
            try {
                act.run();
            } catch (RuntimeException error) {
                say(label + " failed: " + error);
            }
        });
        column.addView(button);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setFitsSystemWindows(true);
        text = new TextView(this);
        text.setText("Errands");
        column.addView(text);
        AccountManager accounts = AccountManager.get(this);
        add("Account", () -> accounts.addAccount(ACCOUNTS, null, null, null, this, done -> {
            try {
                say("added " + done.getResult().getString(AccountManager.KEY_ACCOUNT_NAME) + " of " + accounts.getAccountsByType(ACCOUNTS).length);
            } catch (Exception error) {
                say("no account: " + error);
            }
        }, null));
        add("Token", () -> {
            Account[] all = accounts.getAccountsByType(ACCOUNTS);
            accounts.getAuthToken(all[0], "any", null, this, done -> {
                try {
                    say("token " + done.getResult().getString(AccountManager.KEY_AUTHTOKEN) + ", user data " + accounts.getUserData(all[0], "made"));
                } catch (Exception error) {
                    say("no token: " + error);
                }
            }, null);
        });
        add("Choose account", () -> startActivityForResult(
                AccountManager.newChooseAccountIntent(null, null, new String[] {ACCOUNTS}, null, null, null, null), CHOICE));
        add("Sync", () -> {
            Account account = accounts.getAccountsByType(ACCOUNTS)[0];
            Bundle extras = new Bundle();
            extras.putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true);
            ContentResolver.requestSync(account, AUTHORITY, extras);
            say("syncable " + ContentResolver.getIsSyncable(account, AUTHORITY));
        });
        add("Alarm", () -> {
            PendingIntent later = PendingIntent.getBroadcast(this, 0, new Intent(this, AlarmReceiver.class), PendingIntent.FLAG_IMMUTABLE);
            getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 3000, later);
            say("alarm set");
        });
        add("Job", () -> {
            JobInfo job = new JobInfo.Builder(7, new ComponentName(this, ProbeJob.class)).setMinimumLatency(2000).build();
            say("job scheduled " + getSystemService(JobScheduler.class).schedule(job));
        });
        add("Folder", () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), TREE));
        add("New file", () -> startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "probe.txt"), NEW_FILE));
        add("Read file", () -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), FILE));
        add("Record", this::record);
        add("Settings", () -> startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        add("Install", () -> startActivityForResult(new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse("content://" + AUTHORITY + "/apk"), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), INSTALL));
        add("Battery", () -> {
            BatteryManager battery = getSystemService(BatteryManager.class);
            say("battery " + battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "% charging " + battery.isCharging());
        });
        setContentView(column);
    }

    private void record() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0) {
            requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 9);
            return;
        }
        new Thread(() -> {
            int rate = 48000;
            AudioRecord recorder = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, rate * 2);
            recorder.startRecording();
            short[] heard = new short[rate];
            int count = recorder.read(heard, 0, heard.length);
            recorder.stop();
            recorder.release();
            int peak = 0;
            for (int i = 0; i < Math.max(count, 0); i++) {
                peak = Math.max(peak, Math.abs(heard[i]));
            }
            say("recorded " + count + " with peak " + peak);
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        say("permissions " + Arrays.toString(names) + " " + Arrays.toString(results));
        if (results.length > 0 && results[0] == 0) {
            record();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        Uri uri = data == null ? null : data.getData();
        try {
            if (request == CHOICE && data != null) {
                say("chose " + data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) + " of " + data.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE));
            } else if (request == TREE && uri != null) {
                Uri folder = DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri));
                Uri made = DocumentsContract.createDocument(getContentResolver(), folder, "text/plain", "from probe.txt");
                try (OutputStream stream = getContentResolver().openOutputStream(made)) {
                    stream.write("in a folder".getBytes());
                }
                say("made " + made);
            } else if (request == NEW_FILE && uri != null) {
                try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                    stream.write("a new file".getBytes());
                }
                say("wrote " + uri);
            } else if (request == FILE && uri != null) {
                try (InputStream stream = getContentResolver().openInputStream(uri)) {
                    say("read " + stream.readAllBytes().length + " of " + getContentResolver().getType(uri));
                }
            } else {
                say("request " + request + " ended with " + result);
            }
        } catch (Exception error) {
            say("request " + request + " failed: " + error);
        }
    }
}
