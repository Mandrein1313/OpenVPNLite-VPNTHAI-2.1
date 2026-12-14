package com.vpnthai.app;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.Config;

/**
 * ตรวจว่า layout หน้าจอหลักขยายได้จริง และ view สำคัญที่โค้ดอ้างถึงมีอยู่ครบ
 * (กันปัญหา Resources$NotFoundException / NullPointerException ตอนเปิดแอป)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class LayoutSmokeTest {

    @Test
    public void mainScreenInflatesWithAllRequiredViews() {
        Context ctx = ApplicationProvider.getApplicationContext();
        ctx.setTheme(R.style.AppTheme);

        View root = LayoutInflater.from(ctx).inflate(R.layout.form, null);
        assertNotNull(root);

        int[] required = {
                R.id.main_scroll_view, R.id.toolbar_log, R.id.connect, R.id.disconnect,
                R.id.status, R.id.status_icon, R.id.progress, R.id.profile_group,
                R.id.profile, R.id.profile_name_text, R.id.profile_edit,
                R.id.proxy_group, R.id.proxy, R.id.proxy_edit,
                R.id.server_group, R.id.server, R.id.username_group, R.id.username,
                R.id.password_group, R.id.password, R.id.password_save,
                R.id.pk_password_group, R.id.pk_password, R.id.pk_password_save,
                R.id.cr_group, R.id.challenge, R.id.response,
                R.id.conn_details_group, R.id.conn_details_boxed, R.id.stats_group,
                R.id.stats_expansion_group, R.id.info_group, R.id.duration,
                R.id.bytes_in, R.id.bytes_out, R.id.last_pkt_recv, R.id.details_more_less,
                R.id.bottom_bar, R.id.fab_menu, R.id.button_group
        };
        for (int id : required) {
            assertNotNull("missing view: " + ctx.getResources().getResourceEntryName(id),
                    root.findViewById(id));
        }
    }
}
