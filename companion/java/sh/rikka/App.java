package sh.rikka;

import java.lang.reflect.Method;

/** Prepares a new process as the zygote prepares its own, and then becomes the app it is for. */
public final class App {
    private App() {}

    public static void main(String[] arguments) throws Exception {
        call("android.security.keystore2.AndroidKeyStoreProvider", "install");
        call("android.webkit.WebViewFactory", "prepareWebViewInZygote");
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        activityThread.getMethod("main", String[].class).invoke(null, (Object) arguments);
    }

    private static void call(String type, String name) throws ReflectiveOperationException {
        Method method = Class.forName(type).getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(null);
    }
}
