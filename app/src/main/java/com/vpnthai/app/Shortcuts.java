package com.vpnthai.app;

import net.openvpn.openvpn.*;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;

/**
 * สร้าง "ทางลัดเชื่อมต่อ" แบบใหม่ (Pinned Shortcut)
 * ของเดิมยิง broadcast com.android.launcher.action.INSTALL_SHORTCUT ซึ่ง Android 8+ ไม่รับแล้ว
 */
public final class Shortcuts {
    private static final String TAG = "Shortcuts";
    public static final String EXTRA_PROFILE = "net.openvpn.openvpn.AUTOSTART_PROFILE_NAME";

    private Shortcuts() {
    }

    public static boolean createConnectShortcut(Context context, String profile_name, String label) {
        if (context == null || profile_name == null) return false;
        String title = (label == null || label.trim().isEmpty()) ? profile_name : label.trim();

        try {
            if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                Intent intent = new Intent(context, OpenVPNClient.class)
                        .setAction(Intent.ACTION_MAIN)
                        .putExtra(EXTRA_PROFILE, profile_name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

                ShortcutInfoCompat info = new ShortcutInfoCompat.Builder(context,
                        "vpn_" + Math.abs((profile_name + title).hashCode()) + "_" + System.currentTimeMillis())
                        .setShortLabel(title)
                        .setLongLabel(title)
                        .setIcon(IconCompat.createWithResource(context, R.drawable.icon))
                        .setIntent(intent)
                        .build();

                return ShortcutManagerCompat.requestPinShortcut(context, info, null);
            }
        } catch (Throwable t) {
            Log.e(TAG, "requestPinShortcut failed", t);
        }

        // เครื่องรุ่นเก่า/launcher ที่ยังรองรับ broadcast เดิม
        try {
            Intent shortcutIntent = new Intent(context, OpenVPNClient.class)
                    .setAction(Intent.ACTION_MAIN)
                    .putExtra(EXTRA_PROFILE, profile_name);
            Intent addIntent = new Intent();
            addIntent.putExtra(Intent.EXTRA_SHORTCUT_INTENT, shortcutIntent);
            addIntent.putExtra(Intent.EXTRA_SHORTCUT_NAME, title);
            addIntent.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(context, R.drawable.icon));
            addIntent.setAction("com.android.launcher.action.INSTALL_SHORTCUT");
            context.sendBroadcast(addIntent);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "legacy shortcut failed", t);
            return false;
        }
    }
}
