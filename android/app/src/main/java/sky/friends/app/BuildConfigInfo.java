package sky.friends.app;

import android.content.Context;

/** Версия приложения для строки User-Agent (без зависимости от BuildConfig). */
final class BuildConfigInfo {
    private BuildConfigInfo() {
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1";
        }
    }
}
