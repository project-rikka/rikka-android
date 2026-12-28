package sh.rikka.probe;

import android.accounts.Account;
import android.app.Service;
import android.content.AbstractThreadedSyncAdapter;
import android.content.ContentProviderClient;
import android.content.Intent;
import android.content.SyncResult;
import android.os.Bundle;
import android.os.IBinder;

/** Keeps nothing in step with an account, but tells when it is asked to. */
public final class SyncService extends Service {
    @Override
    public IBinder onBind(Intent intent) {
        return new AbstractThreadedSyncAdapter(this, true) {
            @Override
            public void onPerformSync(Account account, Bundle extras, String authority, ContentProviderClient client, SyncResult result) {
                ErrandsActivity.log("syncs " + account.name + " for " + authority + " with " + extras.keySet());
            }
        }.getSyncAdapterBinder();
    }
}
