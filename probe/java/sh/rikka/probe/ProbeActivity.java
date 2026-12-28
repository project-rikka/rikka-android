package sh.rikka.probe;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Shows the parts nearly every app consists of, and tells the log what works. */
public final class ProbeActivity extends Activity {
    private int presses;

    private Button opener(String label, Class<?> activity) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(view -> startActivity(new Intent(this, activity)));
        return button;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Log.i("Probe", "activity created");
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        TextView text = new TextView(this);
        text.setText("Hello from Android " + android.os.Build.VERSION.RELEASE + " 🦊 こんにちは");
        text.setTextSize(24);
        Button button = new Button(this);
        button.setText("Press");
        button.setOnClickListener(view -> {
            presses++;
            button.setText("Pressed " + presses);
            Log.i("Probe", "pressed " + presses);
        });
        EditText field = new EditText(this);
        field.setHint("Write here");
        column.addView(text);
        column.addView(button);
        column.addView(field, new LinearLayout.LayoutParams(600, LinearLayout.LayoutParams.WRAP_CONTENT));
        Button media = new Button(this);
        media.setText("Sound and film");
        media.setOnClickListener(view -> startActivity(new Intent(this, MediaActivity.class)));
        column.addView(media);
        column.addView(opener("Textures", TexturesActivity.class));
        column.addView(opener("Controllers", InputActivity.class));
        column.addView(opener("Errands", ErrandsActivity.class));
        column.addView(new ProgressBar(this));
        column.addView(new TriangleView(this), new LinearLayout.LayoutParams(400, 400));
        setContentView(column);
        bindService(new Intent(this, ProbeService.class), new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder service) {
                Log.i("Probe", "service answers " + service.pingBinder());
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                Log.i("Probe", "service left");
            }
        }, BIND_AUTO_CREATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.i("Probe", "activity resumed");
        try (android.database.Cursor cursor = getContentResolver().query(
                android.net.Uri.parse("content://sh.rikka.probe.data/x"), null, null, null, null)) {
            Log.i("Probe", "provider gave " + cursor.getCount() + " rows");
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        Log.i("Probe", "focus " + hasFocus);
    }
}
