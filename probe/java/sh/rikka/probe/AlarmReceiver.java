package sh.rikka.probe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Hears what was asked for later, and that the desktop has started. */
public final class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        ErrandsActivity.log("received " + (intent.getAction() == null ? "alarm" : intent.getAction()));
    }
}
