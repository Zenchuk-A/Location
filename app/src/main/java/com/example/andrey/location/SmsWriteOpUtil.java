package com.example.andrey.location;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.RequiresApi;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class SmsWriteOpUtil {
    private static final int OP_WRITE_SMS = 15;

    /**
     * Проверяет разрешение на запись SMS
     */
    public static boolean isWriteEnabled(Context context) {
        // Для Android 6.0+ используем стандартный способ проверки разрешений
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return isWriteEnabledModern(context);
        } else {
            // Для старых версий используем рефлексию
            return isWriteEnabledLegacy(context);
        }
    }

    /**
     * Современный способ проверки разрешения (API 23+)
     */
    @RequiresApi(api = Build.VERSION_CODES.M)
    private static boolean isWriteEnabledModern(Context context) {
        AppOpsManager appOpsManager =
                (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOpsManager == null) return false;

        String opStr = "android:write_sms";
        int mode = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOpsManager.unsafeCheckOpNoThrow(opStr,
                    getUid(context),
                    context.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    /**
     * Устаревший способ через рефлексию (до API 23)
     */
    @SuppressWarnings({"JavaReflectionMemberAccess", "RedundantSuppression"})
    private static boolean isWriteEnabledLegacy(Context context) {
        AppOpsManager appOpsManager =
                (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOpsManager == null) return false;

        try {
            Method checkOpMethod = AppOpsManager.class.getMethod(
                    "checkOp", Integer.TYPE, Integer.TYPE, String.class);

            int result = (Integer) checkOpMethod.invoke(
                    appOpsManager, OP_WRITE_SMS, getUid(context), context.getPackageName());

            return result == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Устанавливает разрешение на запись SMS
     */
    public static boolean setWriteEnabled(Context context, boolean enabled) {
        // Начиная с Android 6.0 приложения не могут изменять свои разрешения
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return false;
        }

        int mode = enabled ? AppOpsManager.MODE_ALLOWED : AppOpsManager.MODE_IGNORED;
        return setModeLegacy(context, OP_WRITE_SMS, getUid(context), mode);
    }

    /**
     * Установка режима через рефлексию (только для старых версий)
     */
    @SuppressWarnings({"JavaReflectionMemberAccess", "RedundantSuppression"})
    private static boolean setModeLegacy(Context context, int code, int uid, int mode) {
        AppOpsManager appOpsManager =
                (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOpsManager == null) return false;

        try {
            Method setModeMethod = AppOpsManager.class.getMethod(
                    "setMode", Integer.TYPE, Integer.TYPE, String.class, Integer.TYPE);

            setModeMethod.invoke(appOpsManager, code, uid, context.getPackageName(), mode);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Получает UID приложения
     */
    private static int getUid(Context context) {
        try {
            return context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), 0).uid;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return 0;
        }
    }
}