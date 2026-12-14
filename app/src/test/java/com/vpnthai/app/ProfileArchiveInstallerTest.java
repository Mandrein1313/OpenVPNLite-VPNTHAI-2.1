package com.vpnthai.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ProfileArchiveInstallerTest {
    @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void repeatedUpdateReplacesOldAndPreviouslyDuplicatedProfiles() throws Exception {
        File source = temporaryFolder.newFolder("zip-extracted");
        File nested = new File(source, "configs");
        assertTrue(nested.mkdirs());
        write(new File(nested, "171.6.89.210 [TH Modes].ovpn"), "client\nremote one.example 1194\n");
        write(new File(nested, "219.100.37.214 [JP public-vpn].ovpn"), "client\nremote two.example 1194\n");
        write(new File(nested, "49.48.219.173 [TH].ovpn"), "client\nremote three.example 1194\n");

        File destination = temporaryFolder.newFolder("app-files");
        write(new File(destination, "old-import-name-one.ovpn"), "stale one");
        write(new File(destination, "old-import-name-two.ovpn"), "stale two");
        write(new File(destination, "old-import-name-three.ovpn"), "stale three");
        File work = temporaryFolder.newFolder("cache");

        assertEquals(3, ProfileArchiveInstaller.install(source, destination, work));
        assertEquals(3, topLevelProfiles(destination));
        assertTrue(new File(destination, "TH Modes.ovpn").isFile());
        assertTrue(new File(destination, "JP public-vpn.ovpn").isFile());
        assertTrue(new File(destination, "TH.ovpn").isFile());

        assertEquals(3, ProfileArchiveInstaller.install(source, destination, work));
        assertEquals("Installing the same archive again must not add entries",
                3, topLevelProfiles(destination));
        assertTrue(new File(destination, "profiles_backup/TH Modes.ovpn").isFile());
    }

    private static int topLevelProfiles(File dir) {
        int count = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(java.util.Locale.US).endsWith(".ovpn")) count++;
            }
        }
        return count;
    }

    private static void write(File file, String content) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
