package com.deseneplay.ui.splash;

import android.app.Activity;
import androidx.core.splashscreen.SplashScreen;

public final class SplashHelper {
    private SplashHelper() {}

    public static SplashScreen install(Activity activity) {
        return SplashScreen.installSplashScreen(activity);
    }
}
