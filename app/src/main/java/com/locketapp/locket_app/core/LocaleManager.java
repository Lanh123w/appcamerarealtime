package com.locketapp.locket_app.core;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public class LocaleManager {
    private static final String PREF_NAME = "locket_prefs";
    private static final String KEY_LANG = "app_lang";

    public static void setLocale(Context context, String languageCode) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_LANG, languageCode).apply();
        
        LocaleListCompat localeList = LocaleListCompat.forLanguageTags(languageCode);
        AppCompatDelegate.setApplicationLocales(localeList);
    }

    public static String getLocale(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_LANG, "vi");
    }

    public static void applyLocale(Context context) {
        String lang = getLocale(context);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang));
    }
}
