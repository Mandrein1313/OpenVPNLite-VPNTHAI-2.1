package com.vpnthai.app;

import net.openvpn.openvpn.*;

import android.app.Activity;
import android.app.AlertDialog.Builder;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.DialogInterface.OnClickListener;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.preference.PreferenceManager;
import android.security.KeyChain;
import android.security.KeyChainAliasCallback;

import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import java.io.IOException;
import java.security.Provider;
import java.security.Provider.Service;
import java.security.Security;
import java.text.DateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import com.vpnthai.app.HttpsClient.AuthContext;
import com.vpnthai.app.HttpsClient.CancelDetect;
import com.vpnthai.app.HttpsClient.CancelDetect.I;
import com.vpnthai.app.HttpsClient.Task;
import com.vpnthai.app.OpenVPNService.ConnectionStats;
import com.vpnthai.app.OpenVPNService.EventMsg;
import com.vpnthai.app.OpenVPNService.EventReceiver;
import com.vpnthai.app.OpenVPNService.LocalBinder;
import com.vpnthai.app.OpenVPNService.LogMsg;
import com.vpnthai.app.OpenVPNService.MergedProfile;
import com.vpnthai.app.OpenVPNService.Profile;
import com.vpnthai.app.OpenVPNService.ProfileList;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public abstract class OpenVPNClientBase extends AppCompatActivity implements EventReceiver {
    private static final String TAG = "OpenVPNClientBase";
    private OpenVPNService mBoundService = null;
    private ServiceConnection mConnection = new ServiceConnection() {
        public void onServiceConnected(ComponentName className, IBinder service) {
            OpenVPNClientBase.this.mBoundService = ((LocalBinder) service).getService();
            Log.d(OpenVPNClientBase.TAG, "CLIBASE: onServiceConnected: " + OpenVPNClientBase.this.mBoundService.toString());
            OpenVPNClientBase.this.mBoundService.client_attach(OpenVPNClientBase.this);
            OpenVPNClientBase.this.post_bind();
        }

        public void onServiceDisconnected(ComponentName className) {
            Log.d(OpenVPNClientBase.TAG, "CLIBASE: onServiceDisconnected");
            OpenVPNClientBase.this.mBoundService = null;
        }
    };

	private Context Task;

	public static final boolean themeSet = false;

	public static final int themeResId = 0;

    protected interface EpkiPost {
        void post_dispatch(String str);
    }

    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    // ---------------------------------------------------------------
    // Android 15/16 บังคับ edge-to-edge (แอปวาดทับแถบสถานะ/แถบนำทาง)
    // ถ้าไม่จัดการ inset เนื้อหาจะถูกแถบสถานะทับ  -> จัดการให้อัตโนมัติทุกหน้าจอ
    // ---------------------------------------------------------------
    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        apply_window_insets();
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        apply_window_insets();
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        apply_window_insets();
    }

    protected void apply_window_insets() {
        try {
            final View content = findViewById(android.R.id.content);
            if (content == null) return;
            ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                int bottom = Math.max(bars.bottom, ime.bottom);
                v.setPadding(bars.left, bars.top, bars.right, bottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(content);
        } catch (Throwable t) {
            Log.e(TAG, "apply_window_insets failed", t);
        }
    }

    protected void doBindService() {
        try {
            bindService(new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_BIND), this.mConnection, Context.BIND_AUTO_CREATE | Context.BIND_IMPORTANT);
        } catch (Throwable t) {
            // Android 12+: การผูกเซอร์วิสอาจถูกจำกัดชั่วคราว (เช่น แอปถูกพัก/ถอนสิทธิ์หลังไม่ได้ใช้งานนาน)
            Log.e(TAG, "doBindService failed", t);
            this.mBoundService = null;
        }
    }

    protected void doUnbindService() {
        Log.d(TAG, "CLIBASE: doUnbindService");
        if (this.mBoundService != null) {
            try {
                this.mBoundService.client_detach(this);
                unbindService(this.mConnection);
            } catch (Throwable t) {
                Log.e(TAG, "doUnbindService failed", t);
            }
            this.mBoundService = null;
        }
    }

    protected void post_bind() {
    }

    public void event(EventMsg ev) {
    }

    public void log(LogMsg lm) {
    }

    public PendingIntent get_configure_intent(int requestCode) {
        return null;
    }

    protected boolean is_active() {
        if (this.mBoundService == null || !this.mBoundService.is_active()) {
            return false;
        }
        return true;
    }

    protected Profile current_profile() {
        if (this.mBoundService != null) {
            try
			{
				return this.mBoundService.get_current_profile();
			}
			catch (IOException e)
			{}
        }
        return null;
    }

    protected ProfileList profile_list() {
        if (this.mBoundService != null) {
            try
				{
					return this.mBoundService.get_profile_list();
				}
				catch (IOException e)
				{}
        }
        return null;
    }

    /** Reload the service's index from files already installed in app-private storage. */
    protected boolean refreshProfileListFromFiles() {
        if (this.mBoundService == null) return false;
        try {
            this.mBoundService.refresh_profile_list();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "refreshProfileListFromFiles failed", e);
            return false;
        }
    }

    protected long max_profile_size() {
        return OpenVPNService.max_profile_size();
    }

    protected MergedProfile merge_parse_profile(String basename, String profile_content) {
        if (this.mBoundService != null) {
            return this.mBoundService.merge_parse_profile(basename, profile_content);
        }
        return null;
    }

    protected ClientAPI_LLVector get_stat_values_full() {
        if (this.mBoundService != null) {
            return this.mBoundService.stat_values_full();
        }
        return null;
    }

    protected ConnectionStats get_connection_stats() {
        if (this.mBoundService != null) {
            return this.mBoundService.get_connection_stats();
        }
        return null;
    }

    protected long get_tunnel_bytes_per_cpu_second() {
        if (this.mBoundService != null) {
            return this.mBoundService.get_tunnel_bytes_per_cpu_second();
        }
        return 0;
    }

    protected EventMsg get_last_event() {
        if (this.mBoundService != null) {
            return this.mBoundService.get_last_event();
        }
        return null;
    }

    protected EventMsg get_last_event_prof_manage() {
        if (this.mBoundService != null) {
            return this.mBoundService.get_last_event_prof_manage();
        }
        return null;
    }

    public ArrayDeque<LogMsg> log_history() {
        if (this.mBoundService != null) {
            return this.mBoundService.log_history();
        }
        return null;
    }

    protected void jellyBeanHackPurge() {
        if (this.mBoundService != null) {
            this.mBoundService.jellyBeanHackPurge();
        }
    }

    protected ProxyList get_proxy_list() {
        if (this.mBoundService != null) {
            return this.mBoundService.proxy_list;
        }
        return null;
    }

    public void gen_proxy_context_expired_event() {
        if (this.mBoundService != null) {
            this.mBoundService.gen_proxy_context_expired_event();
        }
    }

    protected void gen_ui_reset_event(boolean exclude_self) {
        if (this.mBoundService != null) {
            this.mBoundService.gen_ui_reset_event(exclude_self, this);
        }
    }

    protected String get_gui_version(String name) {
        String versionName = "0.0";
        int versionCode = 0;
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            versionName = pi.versionName;
            versionCode = pi.versionCode;
        } catch (Exception e) {
            Log.e(TAG, "cannot obtain version info", e);
        }
        return String.format("%s %s-%d", new Object[]{name, versionName, Integer.valueOf(versionCode)});
    }

    protected void submitConnectIntent(String profile_name, String server, String vpn_proto, String ipv6, String conn_timeout, String username, String password, boolean cache_password, String pk_password, String response, String epki_alias, String compression_mode, String proxy_name, String proxy_username, String proxy_password, boolean proxy_allow_creds_dialog, String gui_version) {
        String prefix = OpenVPNService.INTENT_PREFIX;
        Intent intent = new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_CONNECT).putExtra(prefix + ".PROFILE", profile_name).putExtra(prefix + ".GUI_VERSION", gui_version).putExtra(prefix + ".PROXY_NAME", proxy_name).putExtra(prefix + ".PROXY_USERNAME", proxy_username).putExtra(prefix + ".PROXY_PASSWORD", proxy_password).putExtra(prefix + ".PROXY_ALLOW_CREDS_DIALOG", proxy_allow_creds_dialog).putExtra(prefix + ".SERVER", server).putExtra(prefix + ".PROTO", vpn_proto).putExtra(prefix + ".IPv6", ipv6).putExtra(prefix + ".CONN_TIMEOUT", conn_timeout).putExtra(prefix + ".USERNAME", username).putExtra(prefix + ".PASSWORD", password).putExtra(prefix + ".CACHE_PASSWORD", cache_password).putExtra(prefix + ".PK_PASSWORD", pk_password).putExtra(prefix + ".RESPONSE", response).putExtra(prefix + ".EPKI_ALIAS", epki_alias).putExtra(prefix + ".COMPRESSION_MODE", compression_mode);
        if (this.mBoundService != null) {
            this.mBoundService.client_attach(this);
        }
        startServiceSafely(intent);
        Log.d(TAG, "CLI: submitConnectIntent: " + profile_name);
    }

    /**
     * เริ่มเซอร์วิสแบบปลอดภัย
     * Android 8+ ห้าม startService จากพื้นหลัง และ Android 12+ ต้องเป็น foreground service
     * จึงลอง startService ก่อน ถ้าถูกปฏิเสธจะเปลี่ยนไปใช้ startForegroundService
     */
    protected boolean startServiceSafely(Intent intent) {
        try {
            startService(intent);
            return true;
        } catch (IllegalStateException e) {
            Log.w(TAG, "startService blocked, retry as foreground service", e);
            try {
                ContextCompat.startForegroundService(this, intent);
                return true;
            } catch (Throwable t) {
                Log.e(TAG, "startForegroundService failed", t);
                notify_start_failed();
                return false;
            }
        } catch (Throwable t) {
            Log.e(TAG, "startService failed", t);
            notify_start_failed();
            return false;
        }
    }

    private void notify_start_failed() {
        try {
            Toast.makeText(this, "เริ่มบริการ VPN ไม่สำเร็จ ลองปิดแอปแล้วเปิดใหม่", Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }

    /**
     * เดิมโค้ดยิง startActivity จาก BootReceiver ซึ่ง Android 10+ บล็อกการเปิดหน้าจอจากพื้นหลัง
     * ทำให้ "อัตโนมัติหลังรีบูต" เงียบหายไป เปลี่ยนเป็นแจ้งเตือนให้ผู้ใช้แตะแทน (ทำงานได้ทุกเวอร์ชัน)
     */
    public static void autostart(Context context) {
        try {
            PrefUtil prefs = new PrefUtil(PreferenceManager.getDefaultSharedPreferences(context));
            String profile_name = prefs.get_string("autostart_profile_name");
            if (profile_name == null) return;
            prefs.delete_key("autostart_profile_name");
            if (!prefs.get_boolean("autostart", false)) return;

            if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS") != 0) {
                Log.d(TAG, "CLIBASE: autostart skipped (no notification permission)");
                return;
            }

            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel("openvpn_autostart", "VPN อัตโนมัติ", NotificationManager.IMPORTANCE_DEFAULT);
                ch.setShowBadge(true);
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(context, OpenVPNClient.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("net.openvpn.openvpn.AUTOSTART_PROFILE_NAME", profile_name);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(context, 0, open, piFlags);

            NotificationCompat.Builder b = new NotificationCompat.Builder(context, "openvpn_autostart")
                    .setSmallIcon(R.drawable.icon)
                    .setContentTitle(context.getString(R.string.app))
                    .setContentText("แตะเพื่อเชื่อมต่อ VPN")
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT);
            NotificationManagerCompat.from(context).notify(1643, b.build());
            Log.d(TAG, "CLIBASE: autostart notification for profile='" + profile_name + "'");
        } catch (Throwable t) {
            Log.e(TAG, "autostart failed", t);
        }
    }

    protected Intent buildDisconnectIntent(boolean stop_service) {
        return new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_DISCONNECT).putExtra(OpenVPNService.INTENT_PREFIX + ".STOP", stop_service);
    }

    protected void submitDisconnectIntent(boolean stop_service) {
        Log.d(TAG, "CLIBASE: submitDisconnectIntent");
        startServiceSafely(buildDisconnectIntent(stop_service));
    }

    protected void submitImportProfileIntent(String profile_content, String save_as_filename, boolean merge) {
        String prefix = OpenVPNService.INTENT_PREFIX;
        startServiceSafely(new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_IMPORT_PROFILE).putExtra(prefix + ".CONTENT", profile_content).putExtra(prefix + ".FILENAME", save_as_filename).putExtra(prefix + ".MERGE", merge));
    }

    protected void submitImportProfileViaPathIntent(String profile_path) {
        startServiceSafely(new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_IMPORT_PROFILE_VIA_PATH).putExtra(OpenVPNService.INTENT_PREFIX + ".PATH", profile_path));
    }

    protected void submitDeleteProfileIntent(String profile_name) {
        startServiceSafely(new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_DELETE_PROFILE).putExtra(OpenVPNService.INTENT_PREFIX + ".PROFILE", profile_name));
    }

    protected void submitDeleteProfileIntentWithConfirm(final String profile_name) {
        OnClickListener dialogClickListener = new OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                switch (which) {
                    case -1:
                        OpenVPNClientBase.this.submitDeleteProfileIntent(profile_name);
                        return;
                    default:
                        return;
                }
            }
        };
        new Builder(this).setTitle(R.string.delete_profile_confirm_title).setMessage(profile_name).setPositiveButton(R.string.delete_profile_confirm_yes, dialogClickListener).setNegativeButton(R.string.delete_profile_confirm_cancel, dialogClickListener).show();
    }

    protected void submitRenameProfileIntent(String profile_name, String new_profile_name) {
        String prefix = OpenVPNService.INTENT_PREFIX;
        startServiceSafely(new Intent(this, OpenVPNService.class).setAction(OpenVPNService.ACTION_RENAME_PROFILE).putExtra(prefix + ".PROFILE", profile_name).putExtra(prefix + ".NEW_PROFILE", new_profile_name));
    }


    

    protected void resolveExternalPkiAlias(Profile prof, final EpkiPost next_action) {
        final Handler handler = new Handler();
        final OpenVPNClientBase topthis = this;
        final KeyChainAliasCallback response = new KeyChainAliasCallback() {
            public void alias(final String alias) {
                if (alias != null) {
                    handler.post(new Runnable() {
							public void run() {
								next_action.post_dispatch(alias);
							}
						});
                }
            }
        };
        OnClickListener dialogClickListener = new OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                switch (which) {
                    case -2:
                        next_action.post_dispatch("DISABLE_CLIENT_CERT");
                        return;
                    case -1:
                        KeyChain.choosePrivateKeyAlias(topthis, response, new String[]{"RSA"}, null, null, -1, null);
                        return;
                    default:
                        return;
                }
            }
        };
        if (prof == null || !prof.need_external_pki_alias()) {
            next_action.post_dispatch(null);
        } else {
            new Builder(topthis).setTitle(R.string.select_certificate_title).setMessage(R.string.select_certificate_message).setPositiveButton(R.string.select_certificate_yes, dialogClickListener).setNegativeButton(R.string.select_certificate_no, dialogClickListener).show();
        }
    }

    protected void import_pkcs12(String path) {
        jellyBeanHackPurge();
        try {
            Intent intent = KeyChain.createInstallIntent();
            intent.putExtra("PKCS12", FileUtil.readFileByteArray(path, 262144));
            startActivity(intent);
        } catch (IOException e) {
            ok_dialog(String.format("[ %s ] %s", new Object[]{path, getText(R.string.file_read_error)}));
        }
    }

    protected static String render_duration(int duration) {
        int seconds = duration % 60;
        int minutes = (duration / 60) % 60;
        return String.format("%d:%02d:%02d", new Object[]{Integer.valueOf(duration / 3600), Integer.valueOf(minutes), Integer.valueOf(seconds)});
    }

    protected void ok_dialog(String text) {
        new Builder(this).setTitle(text).setPositiveButton(R.string.ok, new OnClickListener() {
				public void onClick(DialogInterface dialog, int which) {
				}
			}).show();
    }

    protected void ok_dialog(String title, String message) {
        new Builder(this).setTitle(title).setMessage(message).setPositiveButton(R.string.ok, new OnClickListener() {
				public void onClick(DialogInterface dialog, int which) {
				}
			}).show();
    }

    protected boolean action_enter(int actionId, KeyEvent event) {
        return actionId == 5 || actionId == 6 || (actionId == 0 && event != null && event.getAction() == 0 && event.getRepeatCount() == 0);
    }

    protected void raise_file_selection_dialog(int requestCode, int prompt_res_id) {
        startActivityForResult(new Intent(this, FileDialog.class).putExtra(FileDialog.START_PATH, Environment.getExternalStorageDirectory().getAbsolutePath()).putExtra(FileDialog.CAN_SELECT_DIR, false).putExtra(FileDialog.SELECTION_MODE, 1).putExtra(FileDialog.OPTION_ONE_CLICK_SELECT, false).putExtra(FileDialog.OPTION_PROMPT, resString(prompt_res_id)), requestCode);
    }

    protected static String get_app_expire_string() {
        Date expire = OpenVPNService.get_app_expire();
        if (expire != null) {
            return DateFormat.getDateTimeInstance().format(expire);
        }
        return null;
    }

    protected void warn_app_expiration(PrefUtil prefs) {
        String expire_string = get_app_expire_string();
        if (expire_string != null && !expire_string.equals(prefs.get_string("app_expire_string"))) {
            ok_dialog(String.format(resString(R.string.beta_expire_warn), new Object[]{expire_string}));
            prefs.set_string("app_expire_string", expire_string);
        }
    }

    protected static String get_openvpn_core_platform() {
        return OpenVPNService.get_openvpn_core_platform();
    }

    protected void init_default_preferences(PrefUtil prefs) {
        if (!prefs.contains_key("vpn_proto")) {
            prefs.set_string("vpn_proto", "adaptive");
        }
        if (!prefs.contains_key("ipv6")) {
            prefs.set_string("ipv6", "default");
        }
        if (!prefs.contains_key("conn_timeout")) {
            prefs.set_string("conn_timeout", "60");
        }
        if (!prefs.contains_key("compression_mode")) {
            prefs.set_string("compression_mode", "yes");
        }
        if (!prefs.contains_key("tls_version_min_override")) {
            prefs.set_string("tls_version_min_override", "default");
        }
        if (!prefs.contains_key("auto_keyboard")) {
            prefs.set_boolean("auto_keyboard", true);
        }
        if (!prefs.contains_key("google_dns_fallback")) {
            prefs.set_boolean("google_dns_fallback", true);
        }
        if (!prefs.contains_key("autostart_finish_on_connect")) {
            prefs.set_boolean("autostart_finish_on_connect", true);
        }
    }

    protected String resString(int res_id) {
        return getResources().getString(res_id);
    }

    protected void importProfileRemote(AuthContext ac, boolean prefer_autologin, I cancel_source, Runnable on_success, Runnable on_fail, String save_as_filename, boolean enable_cert_dialog, boolean enable_trust_error_dialog) {
        final Handler handler = new Handler();
        final CancelDetect cancel = new CancelDetect(cancel_source);
        final AuthContext authContext = ac;
        final boolean z = prefer_autologin;
        final String str = save_as_filename;
        final Runnable runnable = on_success;
        HttpsClient.run_task(Task, new Task() {
				public void run() {
					try {
						get_session_id(authContext);
						int pavail = profile_types_available(authContext);
						if (z && (pavail & 1) != 0) {
							dispatch_prof(get_profile(authContext, "GetAutologin"));
						} else if ((pavail & 2) != 0) {
							dispatch_prof(get_profile(authContext, "GetUserlogin"));
						} else {
							this.interact.error_dialog(R.string.profile_import_error, R.string.no_profile_types, null);
						}
						close_session(authContext);
					} catch (ErrorDialogException e) {
						e.dispatch(this.interact);
					} catch (Exception e2) {
						Log.e(OpenVPNClientBase.TAG, "import_profile", e2);
						this.interact.error_dialog(R.string.profile_import_error, 0, e2);
					}
				}

				private void dispatch_prof(final String profile_content) {
					handler.post(new Runnable() {
							public void run() {
								if (!cancel.is_canceled()) {
									if (str != null) {
										OpenVPNClientBase.this.submitImportProfileIntent(profile_content, str, true);
									} else {
										OpenVPNClientBase.this.submitImportProfileIntent(profile_content, "client.ovpn", true);
									}
									handler.post(runnable);
								}
							}
						});
				}
			}, cancel_source, on_fail, enable_cert_dialog, enable_trust_error_dialog, max_profile_size());
    }

    protected void dumpCryptoAlgs() {
        try {
            for (Provider provider : Security.getProviders()) {
                Log.d(TAG, "CRYPTO provider: " + provider.getName() + " ****************");
                for (Service service : provider.getServices()) {
                    Log.d(TAG, "CRYPTO algorithm: " + service.getAlgorithm());
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "dumpCryptoAlgs", e);
        }
    }
}
