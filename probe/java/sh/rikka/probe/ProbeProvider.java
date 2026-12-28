package sh.rikka.probe;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

public final class ProbeProvider extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String filter, String[] values, String order) {
        MatrixCursor cursor = new MatrixCursor(new String[] {"name"});
        cursor.addRow(new Object[] {"one"});
        cursor.addRow(new Object[] {"two"});
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "text/plain";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(new File(getContext().getPackageCodePath()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String filter, String[] values) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String filter, String[] arguments) {
        return 0;
    }
}
