/*
 * Copyright (c) 2026 N-Gage Play Contributors
 * Based on EKA2L1 project (GPLv3).
 */

package com.github.eka2l1.ngage;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.documentfile.provider.DocumentFile;

import com.github.eka2l1.R;
import com.github.eka2l1.emu.Emulator;
import com.github.eka2l1.util.FileUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Stages Android SAF (content://) files and directory trees into app-private POSIX cache
 * before handing paths to the native C++ EKA2L1 installers, preventing Android 10-15
 * Scoped Storage failures across ROM, RPKG, VPL/FPSX firmware, archive, and N-Gage game installs.
 */
public final class NGageFileStaging {
    private static final String STAGE_ROOT_NAME = "ngage_stage";
    private static final int COPY_BUFFER_SIZE = 32768;

    private NGageFileStaging() {
    }

    @NonNull
    public static String getDisplayName(@NonNull Context context, @Nullable String uriOrPath) {
        if (uriOrPath == null || uriOrPath.isEmpty()) {
            return "";
        }
        if (uriOrPath.startsWith("/")) {
            return new File(uriOrPath).getName();
        }
        try {
            Uri uri = Uri.parse(uriOrPath);
            if (ContentResolver.SCHEME_FILE.equals(uri.getScheme()) && uri.getPath() != null) {
                return new File(uri.getPath()).getName();
            }
            try (Cursor cursor = context.getContentResolver().query(
                    uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0) {
                        String name = cursor.getString(idx);
                        if (name != null && !name.isEmpty()) {
                            return sanitizeFileName(name);
                        }
                    }
                }
            }
            String last = uri.getLastPathSegment();
            if (last != null && !last.isEmpty()) {
                int slash = last.lastIndexOf('/');
                if (slash >= 0 && slash + 1 < last.length()) {
                    last = last.substring(slash + 1);
                }
                int colon = last.lastIndexOf(':');
                if (colon >= 0 && colon + 1 < last.length()) {
                    last = last.substring(colon + 1);
                }
                return sanitizeFileName(last);
            }
        } catch (Exception ignored) {
        }
        return uriOrPath;
    }

    /**
     * Ensures a single file (ROM, RPKG, VPL, ZIP/7Z/RAR archive) is readable via a real local POSIX path.
     */
    @NonNull
    public static File stageFile(@NonNull Context context, @NonNull String uriOrPath,
                                 @NonNull String subDir, @NonNull String fallbackName) throws IOException {
        if (uriOrPath.startsWith("/")) {
            File direct = new File(uriOrPath);
            if (direct.isFile() && direct.canRead()) {
                return direct;
            }
        }
        Uri uri = Uri.parse(uriOrPath);
        if (ContentResolver.SCHEME_FILE.equals(uri.getScheme()) && uri.getPath() != null) {
            File direct = new File(uri.getPath());
            if (direct.isFile() && direct.canRead()) {
                return direct;
            }
        }

        File stageDir = prepareStageDir(context, subDir, false);
        String name = getDisplayName(context, uriOrPath);
        if (name.isEmpty()) {
            name = fallbackName;
        }
        File outFile = new File(stageDir, sanitizeFileName(name));
        copyUriToFile(context.getContentResolver(), uri, outFile);
        return outFile;
    }

    /**
     * Stages a folder (e.g. Nokia VPL+FPSX firmware folder or N-Gage game card folder) into
     * a real local POSIX directory so native C++ file enumeration and path joins work reliably.
     */
    @NonNull
    public static File stageFolder(@NonNull Context context, @NonNull String treeUriOrPath,
                                   @NonNull String subDir) throws IOException {
        if (treeUriOrPath.startsWith("/")) {
            File direct = new File(treeUriOrPath);
            if (direct.isDirectory() && direct.canRead()) {
                return direct;
            }
        }
        Uri uri = Uri.parse(treeUriOrPath);
        if (ContentResolver.SCHEME_FILE.equals(uri.getScheme()) && uri.getPath() != null) {
            File direct = new File(uri.getPath());
            if (direct.isDirectory() && direct.canRead()) {
                return direct;
            }
        }

        DocumentFile root = DocumentFile.fromTreeUri(context, uri);
        if (root == null || !root.exists() || !root.isDirectory()) {
            throw new IOException("Cannot access selected folder");
        }

        File stageDir = prepareStageDir(context, subDir, true);
        copyDocumentTree(context.getContentResolver(), root, stageDir);
        return stageDir;
    }

    public static void cleanupStage(@NonNull Context context, @NonNull String subDir) {
        File dir = new File(new File(context.getCacheDir(), STAGE_ROOT_NAME), subDir);
        if (dir.exists()) {
            FileUtils.deleteDirectory(dir);
        }
    }

    @NonNull
    public static CharSequence mapDeviceInstallError(@NonNull Context context, @NonNull Throwable e) {
        String msg = e.getMessage();
        int code = -1;
        if (msg != null) {
            try {
                code = Integer.parseInt(msg.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        switch (code) {
            case Emulator.INSTALL_DEVICE_ERROR_ALREADY_EXIST:
                return context.getText(R.string.install_already_exist);
            case Emulator.INSTALL_DEVICE_ERROR_DETERMINE_PRODUCT_FAIL:
                return context.getText(R.string.install_product_determine_fail);
            case Emulator.INSTALL_DEVICE_ERROR_INSUFFICENT:
                return context.getText(R.string.install_rpkg_insufficent_size);
            case Emulator.INSTALL_DEVICE_ERROR_NOT_EXIST:
                return context.getText(R.string.install_rpkg_file_not_found);
            case Emulator.INSTALL_DEVICE_ERROR_RPKG_CORRUPT:
                return context.getText(R.string.install_rpkg_corrupt);
            case Emulator.INSTALL_DEVICE_ERROR_ROM_FAIL_TO_COPY:
                return context.getText(R.string.install_rom_fail_to_copy);
            case Emulator.INSTALL_DEVICE_ERROR_VPL_FILE_INVALID:
                return context.getText(R.string.install_device_vpl_invalid_msg);
            case Emulator.INSTALL_DEVICE_ERROR_ROM_CORRUPTED:
                return context.getText(R.string.install_device_rom_corrupt_msg);
            case Emulator.INSTALL_DEVICE_ERROR_ROFS_CORRUPTED:
                return context.getText(R.string.install_device_rofs_corrupt_msg);
            case Emulator.INSTALL_DEVICE_ERROR_FPSX_CORRUPTED:
                return context.getText(R.string.install_device_fpsx_corrupt_msg);
            case Emulator.INSTALL_DEVICE_ERROR_RPKG_MISSING:
                return context.getText(R.string.ngage_install_rpkg_missing);
            case Emulator.INSTALL_DEVICE_ERROR_ARCHIVE_CORRUPT:
                return context.getText(R.string.ngage_install_archive_corrupt);
            case Emulator.INSTALL_DEVICE_ERROR_ARCHIVE_NO_DEVICE:
                return context.getText(R.string.ngage_install_archive_no_device);
            case Emulator.INSTALL_DEVICE_ERROR_GENERAL_FAILURE:
                return context.getText(R.string.ngage_install_general_error);
            default:
                if (msg != null && !msg.isEmpty() && code < 0) {
                    return context.getString(R.string.ngage_install_io_error, msg);
                }
                return context.getText(R.string.ngage_install_general_error);
        }
    }

    private static File prepareStageDir(@NonNull Context context, @NonNull String subDir, boolean cleanFirst) throws IOException {
        File dir = new File(new File(context.getCacheDir(), STAGE_ROOT_NAME), subDir);
        if (cleanFirst && dir.exists()) {
            FileUtils.deleteDirectory(dir);
        }
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create staging directory: " + dir.getAbsolutePath());
        }
        return dir;
    }

    private static void copyDocumentTree(@NonNull ContentResolver resolver,
                                         @NonNull DocumentFile srcDir,
                                         @NonNull File dstDir) throws IOException {
        DocumentFile[] children = srcDir.listFiles();
        for (DocumentFile child : children) {
            String name = child.getName();
            if (name == null || name.isEmpty()) {
                continue;
            }
            String safeName = sanitizeFileName(name);
            File target = new File(dstDir, safeName);
            if (child.isDirectory()) {
                if (!target.exists() && !target.mkdirs()) {
                    throw new IOException("Cannot create directory: " + safeName);
                }
                copyDocumentTree(resolver, child, target);
            } else if (child.isFile()) {
                copyUriToFile(resolver, child.getUri(), target);
            }
        }
    }

    private static void copyUriToFile(@NonNull ContentResolver resolver,
                                      @NonNull Uri uri,
                                      @NonNull File outFile) throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Cannot open selected file");
            }
            try (OutputStream out = new FileOutputStream(outFile)) {
                byte[] buffer = new byte[COPY_BUFFER_SIZE];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            }
        }
    }

    @NonNull
    private static String sanitizeFileName(@NonNull String name) {
        String cleaned = name.replace('\\', '_').replace('/', '_');
        if (cleaned.equals(".") || cleaned.equals("..")) {
            return "file";
        }
        return cleaned;
    }
}
