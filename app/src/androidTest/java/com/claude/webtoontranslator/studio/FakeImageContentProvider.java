package com.claude.webtoontranslator.studio;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;

/** In-memory image fixture provider; encoded bytes are never written to disk. */
public final class FakeImageContentProvider extends ContentProvider {
    public static final String AUTHORITY = "com.claude.webtoontranslator.image-test";
    private static final Object LOCK = new Object();
    private static byte[] encodedBytes;
    private static String mimeType = "image/png";

    @Override public boolean onCreate() { return true; }

    @Override
    public String getType(Uri uri) {
        synchronized (LOCK) { return mimeType; }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Fixture provider is read-only");
        final byte[] snapshot;
        synchronized (LOCK) {
            if (encodedBytes == null || encodedBytes.length == 0) {
                throw new FileNotFoundException("No image fixture is configured");
            }
            snapshot = encodedBytes.clone();
        }

        final ParcelFileDescriptor[] pipe;
        try {
            pipe = ParcelFileDescriptor.createPipe();
        } catch (IOException failure) {
            Arrays.fill(snapshot, (byte) 0);
            FileNotFoundException wrapped =
                    new FileNotFoundException("Unable to create image fixture pipe");
            wrapped.initCause(failure);
            throw wrapped;
        }

        Thread writer = new Thread(() -> {
            try (ParcelFileDescriptor.AutoCloseOutputStream output =
                         new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                output.write(snapshot);
                output.flush();
            } catch (IOException ignored) {
                // The decoder can close early after rejecting a malformed fixture.
            } finally {
                Arrays.fill(snapshot, (byte) 0);
            }
        }, "irisora-image-fixture-writer");
        writer.start();
        return pipe[0];
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("reset".equals(method)) {
            clearFixture();
            return new Bundle();
        }
        if ("configure".equals(method)) {
            byte[] supplied = extras == null ? null : extras.getByteArray("encoded");
            if (supplied == null || supplied.length == 0) {
                throw new IllegalArgumentException("A non-empty encoded image fixture is required");
            }
            String requestedMime = arg == null ? "image/png" : arg;
            if (!requestedMime.startsWith("image/")) {
                throw new IllegalArgumentException("Fixture MIME type must be an image type");
            }
            synchronized (LOCK) {
                if (encodedBytes != null) Arrays.fill(encodedBytes, (byte) 0);
                encodedBytes = supplied.clone();
                mimeType = requestedMime;
            }
            return new Bundle();
        }
        throw new IllegalArgumentException("Unknown image fixture provider method: " + method);
    }

    private static void clearFixture() {
        synchronized (LOCK) {
            if (encodedBytes != null) Arrays.fill(encodedBytes, (byte) 0);
            encodedBytes = null;
            mimeType = "image/png";
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        throw new UnsupportedOperationException("No metadata rows are exposed");
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only image fixture provider");
    }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only image fixture provider");
    }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only image fixture provider");
    }
}
