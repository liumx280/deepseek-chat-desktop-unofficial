package com.liumx.deepseekchat;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 只服务于本应用 cache/captures 目录的最小 ContentProvider。
 * 相机 App 拿不到 file:// 输出地址（targetSdk >= 24 会抛 FileUriExposedException），
 * 所以拍照结果必须通过 content:// 传递并单独授权。
 */
public class FilesProvider extends ContentProvider {

    public static final String AUTHORITY = "com.liumx.deepseekchat.files";
    private static final String ROOT = "captures";

    public static Uri uriFor(File file) {
        return Uri.parse("content://" + AUTHORITY + "/" + ROOT + "/" + file.getName());
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || name.contains("..") || name.contains("/") || name.contains("\\")) {
            throw new FileNotFoundException("bad name: " + uri);
        }
        File base = new File(getContext().getCacheDir(), ROOT).getAbsoluteFile();
        File target = new File(base, name);
        int flags = "r".equals(mode)
                ? ParcelFileDescriptor.MODE_READ_ONLY
                : ParcelFileDescriptor.MODE_READ_WRITE
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        return ParcelFileDescriptor.open(target, flags);
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
