package sh.rikka;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;

/** Draws the icons of apps into files of a folder, for the desktop. */
public final class Icons {
    private static final int USAGE = 2;

    private Icons() {}

    public static void main(String[] arguments) throws Exception {
        if (arguments.length < 3) {
            System.err.println("usage: Icons <folder> <size> <package>...");
            System.exit(USAGE);
        }
        File folder = new File(arguments[0]);
        int size = Integer.parseInt(arguments[1]);
        Looper.prepareMainLooper();
        PackageManager packages = systemContext().getPackageManager();
        boolean isDone = true;
        for (int index = 2; index < arguments.length; index++) {
            try {
                draw(packages, arguments[index], size, folder);
            } catch (Exception error) {
                isDone = false;
                System.err.println(arguments[index] + ": " + error);
            }
        }
        System.exit(isDone ? 0 : 1);
    }

    private static Context systemContext() throws ReflectiveOperationException {
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Object main = activityThread.getMethod("systemMain").invoke(null);
        return (Context) activityThread.getMethod("getSystemContext").invoke(main);
    }

    private static Drawable load(PackageManager packages, String name) throws Exception {
        Intent launch = packages.getLaunchIntentForPackage(name);
        ComponentName activity = launch == null ? null : launch.getComponent();
        return activity == null ? packages.getApplicationIcon(name) : packages.getActivityIcon(activity);
    }

    private static void draw(PackageManager packages, String name, int size, File folder) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Drawable icon = load(packages, name);
        icon.setBounds(0, 0, size, size);
        icon.draw(new Canvas(bitmap));
        File draft = new File(folder, name + ".draft");
        try (FileOutputStream file = new FileOutputStream(draft)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, file);
        }
        if (!draft.renameTo(new File(folder, name + ".png"))) {
            throw new java.io.IOException("failed to put the picture in its place");
        }
    }
}
