package sh.rikka.probe;

import android.accounts.AbstractAccountAuthenticator;
import android.accounts.Account;
import android.accounts.AccountAuthenticatorResponse;
import android.accounts.AccountManager;
import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;

/** Looks after the accounts of the probe. */
public final class AccountService extends Service {
    private final class Authenticator extends AbstractAccountAuthenticator {
        Authenticator() {
            super(AccountService.this);
        }

        @Override
        public Bundle addAccount(AccountAuthenticatorResponse response, String type, String token, String[] features, Bundle options) {
            Bundle result = new Bundle();
            result.putParcelable(AccountManager.KEY_INTENT, new Intent(AccountService.this, AccountActivity.class)
                    .putExtra(AccountManager.KEY_ACCOUNT_AUTHENTICATOR_RESPONSE, response));
            return result;
        }

        @Override
        public Bundle getAuthToken(AccountAuthenticatorResponse response, Account account, String type, Bundle options) {
            Bundle result = new Bundle();
            result.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
            result.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
            result.putString(AccountManager.KEY_AUTHTOKEN, type + " for " + account.name + " and "
                    + options.getString(AccountManager.KEY_ANDROID_PACKAGE_NAME));
            return result;
        }

        @Override
        public Bundle editProperties(AccountAuthenticatorResponse response, String type) {
            return null;
        }

        @Override
        public Bundle confirmCredentials(AccountAuthenticatorResponse response, Account account, Bundle options) {
            return null;
        }

        @Override
        public String getAuthTokenLabel(String type) {
            return type;
        }

        @Override
        public Bundle updateCredentials(AccountAuthenticatorResponse response, Account account, String type, Bundle options) {
            return null;
        }

        @Override
        public Bundle hasFeatures(AccountAuthenticatorResponse response, Account account, String[] features) {
            Bundle result = new Bundle();
            result.putBoolean(AccountManager.KEY_BOOLEAN_RESULT, true);
            return result;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return new Authenticator().getIBinder();
    }
}
