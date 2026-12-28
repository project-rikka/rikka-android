package sh.rikka.probe;

import android.accounts.Account;
import android.accounts.AccountAuthenticatorResponse;
import android.accounts.AccountManager;
import android.app.Activity;
import android.content.ContentResolver;
import android.os.Bundle;
import android.widget.Button;

/** Signs in without asking for anything. */
public final class AccountActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AccountAuthenticatorResponse response = getIntent().getParcelableExtra(
                AccountManager.KEY_ACCOUNT_AUTHENTICATOR_RESPONSE, AccountAuthenticatorResponse.class);
        Button button = new Button(this);
        button.setText("Sign in");
        button.setOnClickListener(view -> {
            AccountManager accounts = AccountManager.get(this);
            Account account = new Account("person" + accounts.getAccountsByType(ErrandsActivity.ACCOUNTS).length, ErrandsActivity.ACCOUNTS);
            Bundle data = new Bundle();
            data.putString("made", "by probe");
            boolean isNew = accounts.addAccountExplicitly(account, "secret", data);
            ContentResolver.setSyncAutomatically(account, ErrandsActivity.AUTHORITY, true);
            ErrandsActivity.log("account is new " + isNew);
            Bundle result = new Bundle();
            result.putString(AccountManager.KEY_ACCOUNT_NAME, account.name);
            result.putString(AccountManager.KEY_ACCOUNT_TYPE, account.type);
            response.onResult(result);
            finish();
        });
        setContentView(button);
    }
}
