package com.vpnthai.app;

import net.openvpn.openvpn.*;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

public class OpenVPNPrefs extends AppCompatActivity {

    private static final String TAG = "OpenVPNPrefs";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ซ่อนแถบชื่อแอป
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        if (getActionBar() != null) {
            getActionBar().hide();
        }

        // ตั้งพื้นหลังเป็นสีมืดให้เข้ากับ AppTheme
        getWindow().getDecorView().setBackgroundColor(0xFF121212);

        // ตั้งสี Status Bar ให้มืด
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.BLACK);
            getWindow().setNavigationBarColor(0xFF111827);
        }

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(android.R.id.content, new SettingsFragment())
                    .commit();
        }

        // Android 15/16 edge-to-edge: กันเนื้อหาถูกแถบสถานะทับ
        apply_insets();
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        apply_insets();
    }

    private void apply_insets() {
        try {
            View content = findViewById(android.R.id.content);
            if (content == null) return;
            ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(content);
        } catch (Throwable t) {
            Log.e(TAG, "apply_insets failed", t);
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.preferences, rootKey);
        }

        @Override
        public boolean onPreferenceTreeClick(Preference preference) {
            String key = preference.getKey();
            if (key == null) return super.onPreferenceTreeClick(preference);

            try {
                switch (key) {
                    case "pref_repair_profiles":
                        launch_main_with_update(true);
                        return true;
                    case "pref_check_update":
                        launch_main_with_update(false);
                        return true;
                    case "pref_notification":
                        request_notifications();
                        return true;
                    case "pref_battery":
                        open_battery_settings();
                        return true;
                    case "pref_app_info":
                        open_app_info();
                        return true;
                    default:
                        break;
                }
            } catch (Throwable t) {
                Log.e(TAG, "preference click failed: " + key, t);
                toast("เปิดการตั้งค่าไม่สำเร็จ: " + t.getMessage());
            }
            return super.onPreferenceTreeClick(preference);
        }

        private void launch_main_with_update(boolean force) {
            if (getContext() == null) return;
            Intent i = new Intent(getContext(), OpenVPNClient.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(OpenVPNClient.EXTRA_FORCE_UPDATE, true);
            startActivity(i);
            if (getActivity() != null) getActivity().finish();
        }

        private void request_notifications() {
            if (getActivity() == null) return;
            if (Build.VERSION.SDK_INT < 33) {
                toast("เครื่องนี้ไม่ต้องขอสิทธิ์แจ้งเตือน");
                return;
            }
            if (ContextCompat.checkSelfPermission(requireContext(), "android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                toast("อนุญาตการแจ้งเตือนอยู่แล้ว");
                return;
            }
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1001);
        }

        private void open_battery_settings() {
            if (getContext() == null) return;
            try {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + requireContext().getPackageName()));
                startActivity(i);
            } catch (Throwable t) {
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                startActivity(i);
            }
        }

        private void open_app_info() {
            if (getContext() == null) return;
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + requireContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            toast("ถ้าเห็น 'หยุดชั่วคราวเมื่อไม่ใช้งาน' ให้ปิดไว้");
        }

        private void toast(String msg) {
            try {
                Context ctx = getContext();
                if (ctx != null) Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
            } catch (Throwable ignored) {
            }
        }
    }
}
