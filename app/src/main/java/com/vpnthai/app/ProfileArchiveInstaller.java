package com.vpnthai.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Installs a complete downloaded profile set without leaving stale profiles behind. */
final class ProfileArchiveInstaller {
    private static final String PROFILE_SUFFIX = ".ovpn";
    private static final String BACKUP_DIR = "profiles_backup";
    private static final String STAGING_DIR = "profiles_install_stage";

    private ProfileArchiveInstaller() {}

    static int install(File sourceDir, File destinationDir, File workDir) throws IOException {
        List<File> sources = new ArrayList<>();
        collectProfiles(sourceDir, sources);
        if (sources.isEmpty()) {
            throw new IOException("ในแพ็กเกจไม่มีไฟล์ .ovpn");
        }
        if (!destinationDir.isDirectory() && !destinationDir.mkdirs()) {
            throw new IOException("สร้างโฟลเดอร์โปรไฟล์ไม่ได้");
        }
        if (!workDir.isDirectory() && !workDir.mkdirs()) {
            throw new IOException("สร้างโฟลเดอร์ทำงานไม่ได้");
        }

        File stageDir = new File(workDir, STAGING_DIR);
        deleteRecursive(stageDir);
        if (!stageDir.mkdirs() && !stageDir.isDirectory()) {
            throw new IOException("สร้างโฟลเดอร์ติดตั้งชั่วคราวไม่ได้");
        }

        try {
            Map<String, File> stagedByName = new HashMap<>();
            for (File src : sources) {
                String targetName = normalizeProfileName(src.getName());
                String key = targetName.toLowerCase(Locale.US);
                File existing = stagedByName.get(key);
                if (existing != null) {
                    if (filesEqual(existing, src)) continue;
                    throw new IOException("ชื่อโปรไฟล์ซ้ำกันใน ZIP: " + targetName);
                }
                File staged = new File(stageDir, targetName);
                copyFile(src, staged);
                stagedByName.put(key, staged);
            }

            File backupDir = new File(destinationDir, BACKUP_DIR);
            deleteRecursive(backupDir);
            if (!backupDir.mkdirs() && !backupDir.isDirectory()) {
                throw new IOException("สร้างโฟลเดอร์สำรองไม่ได้");
            }
            List<File> oldProfiles = topLevelProfiles(destinationDir);
            for (File old : oldProfiles) {
                copyFile(old, new File(backupDir, old.getName()));
            }

            try {
                for (File old : oldProfiles) {
                    if (!old.delete()) throw new IOException("ลบโปรไฟล์เดิมไม่ได้: " + old.getName());
                }
                File[] stagedProfiles = stageDir.listFiles();
                if (stagedProfiles == null || stagedProfiles.length == 0) {
                    throw new IOException("ไม่มีโปรไฟล์ที่พร้อมติดตั้ง");
                }
                int installed = 0;
                for (File staged : stagedProfiles) {
                    if (!staged.isFile() || !isProfile(staged)) continue;
                    copyFile(staged, new File(destinationDir, staged.getName()));
                    installed++;
                }
                if (installed == 0) throw new IOException("ไม่มีโปรไฟล์ที่พร้อมติดตั้ง");
                return installed;
            } catch (IOException installFailure) {
                // Roll back the complete previous set if any part of installation failed.
                for (File current : topLevelProfiles(destinationDir)) {
                    if (!current.delete()) installFailure.addSuppressed(
                            new IOException("ลบไฟล์ติดตั้งที่ผิดพลาดไม่ได้: " + current.getName()));
                }
                File[] backups = backupDir.listFiles();
                if (backups != null) {
                    for (File backup : backups) {
                        if (backup.isFile() && isProfile(backup)) {
                            try {
                                copyFile(backup, new File(destinationDir, backup.getName()));
                            } catch (IOException restoreFailure) {
                                installFailure.addSuppressed(restoreFailure);
                            }
                        }
                    }
                }
                throw installFailure;
            }
        } finally {
            deleteRecursive(stageDir);
        }
    }

    private static void collectProfiles(File dir, List<File> out) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) collectProfiles(file, out);
            else if (isProfile(file)) out.add(file);
        }
    }

    private static List<File> topLevelProfiles(File dir) {
        List<File> profiles = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && isProfile(file)) profiles.add(file);
            }
        }
        return profiles;
    }

    private static boolean isProfile(File file) {
        return file.getName().toLowerCase(Locale.US).endsWith(PROFILE_SUFFIX);
    }

    private static String normalizeProfileName(String name) {
        String base = name.substring(0, name.length() - PROFILE_SUFFIX.length());
        int open = base.indexOf('[');
        int close = base.lastIndexOf(']');
        if (open >= 0 && close > open) base = base.substring(open + 1, close).trim();
        base = base.replace('+', ' ').replaceAll("\\s+", " ").trim();
        if (base.isEmpty()) base = "profile";
        return base + PROFILE_SUFFIX;
    }

    private static boolean filesEqual(File first, File second) throws IOException {
        if (first.length() != second.length()) return false;
        try (InputStream a = new FileInputStream(first); InputStream b = new FileInputStream(second)) {
            byte[] left = new byte[8192];
            byte[] right = new byte[8192];
            while (true) {
                int n1 = a.read(left);
                int n2 = b.read(right);
                if (n1 != n2) return false;
                if (n1 < 0) return true;
                for (int i = 0; i < n1; i++) if (left[i] != right[i]) return false;
            }
        }
    }

    private static void copyFile(File source, File destination) throws IOException {
        try (InputStream in = new FileInputStream(source);
             OutputStream out = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            out.flush();
        }
    }

    private static void deleteRecursive(File file) throws IOException {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursive(child);
            }
        }
        if (!file.delete()) throw new IOException("ลบไฟล์ชั่วคราวไม่ได้: " + file.getName());
    }
}
