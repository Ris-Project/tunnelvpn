package com.oneftunnel.update;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * ContentProvider MINIMAL untuk membagikan file APK hasil unduhan update ke
 * installer sistem (authority: com.oneftunnel.app.apupdate = getPackageName()
 * + ".apupdate", path: /apk/<nama-file> -> files/update/<nama-file>).
 *
 * Kenapa TIDAK memakai androidx.core.content.FileProvider: APK dasar
 * 1FTunnel di-build dengan R8 minify — kelas FileProvider (unused) DIHAPUS
 * dari dex, jadi referensi ke sana akan NoClassDefFoundError saat runtime.
 * Provider ini hanya pakai API framework Android, self-contained di dex
 * classes3 milik fitur Config Gratis 1FTunnel.
 *
 * Aman: exported=false (hanya app ini + komponen yang diberi grant URI
 * permission bisa membaca), path dibatasi folder files/update dan nama file
 * sederhana (tanpa '/', tanpa '..').
 */
public class UpdateFileProvider extends ContentProvider {

    private static final String TYPE_APK = "application/vnd.android.package-archive";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        File f = fileFor(uri);
        if (f == null || !f.exists()) {
            throw new FileNotFoundException(uri.toString());
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private File fileFor(Uri uri) {
        try {
            String path = uri.getPath();
            if (path == null || !path.startsWith("/apk/")) return null;
            String name = path.substring("/apk/".length());
            if (name.length() == 0 || name.contains("/")
                    || name.contains("\\") || name.contains("..")) {
                return null;
            }
            File dir = new File(getContext().getFilesDir(), "update");
            return new File(dir, name);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public String getType(Uri uri) {
        return TYPE_APK;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null; // installer cukup membuka stream lewat openFile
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
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }
}
