package com.aeroflyconnect.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.ApplicationExitInfo;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.util.List;

/** Keeps why the app closed by itself and shows it on the next start, so it can be copied and reported. */
final class CrashLog {
    private static boolean installed;

    static void install(Context c) {
        if (installed) return;
        installed = true;
        final SharedPreferences p = c.getApplicationContext().getSharedPreferences("crash", Context.MODE_PRIVATE);
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                p.edit().putString("stack", t.getName() + "\n" + Log.getStackTraceString(e)).commit();
                if (old != null) old.uncaughtException(t, e);
            }
        });
    }

    static void show(final Activity a) {
        SharedPreferences p = a.getSharedPreferences("crash", Context.MODE_PRIVATE);
        String stack = p.getString("stack", "");
        String exit = "";
        if (Build.VERSION.SDK_INT >= 30) {
            ActivityManager am = (ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE);
            List<ApplicationExitInfo> l = am.getHistoricalProcessExitReasons(null, 0, 1);
            if (!l.isEmpty() && l.get(0).getTimestamp() != p.getLong("seen", 0)) {
                ApplicationExitInfo i = l.get(0);
                p.edit().putLong("seen", i.getTimestamp()).apply();
                int r = i.getReason();
                if (r != ApplicationExitInfo.REASON_USER_REQUESTED && r != ApplicationExitInfo.REASON_EXIT_SELF)
                    exit = "reason=" + r + " status=" + i.getStatus() + " importance=" + i.getImportance()
                            + " pss=" + i.getPss() / 1024 + "MB " + i.getDescription();
            }
        }
        if (stack.isEmpty() && exit.isEmpty()) return;
        p.edit().remove("stack").apply();
        final String text = Build.MODEL + " Android " + Build.VERSION.RELEASE + "\n" + exit + "\n" + stack;
        new AlertDialog.Builder(a)
                .setTitle(Api.t(a, "The app closed by itself", "O app fechou sozinho"))
                .setMessage(text)
                .setPositiveButton(Api.t(a, "Copy", "Copiar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("crash", text));
                    }
                })
                .setNegativeButton("OK", null)
                .show();
    }
}
