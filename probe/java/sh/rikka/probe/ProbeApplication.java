package sh.rikka.probe;

import android.app.Application;
import android.util.Log;

public final class ProbeApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Log.i("Probe", "application created in " + getProcessName() + " for " + getApplicationInfo().uid);
    }
}
