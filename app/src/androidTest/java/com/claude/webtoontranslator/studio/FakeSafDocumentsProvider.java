package com.claude.webtoontranslator.studio;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.os.ParcelFileDescriptor;

import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import android.provider.DocumentsContract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Java-only test provider hosted by the separate instrumentation APK process. */
public final class FakeSafDocumentsProvider extends ContentProvider {
    public static final String AUTHORITY = "com.claude.webtoontranslator.saf-test";
    public static final String ROOT_ID = "root";
    public static final String ROOT_NAME = "Fixture folder";

    public static final class Mode {
        public static final String NORMAL = "NORMAL";
        public static final String NULL_CURSOR = "NULL_CURSOR";
        public static final String THROW = "THROW";
        public static final String MISSING_REQUIRED_COLUMNS = "MISSING_REQUIRED_COLUMNS";
        public static final String BLOCK_UNTIL_CANCELLED = "BLOCK_UNTIL_CANCELLED";
        private Mode() {}
    }

    public static final class Row {
        public final String documentId;
        public final String displayName;
        public final String mimeType;
        public final Long sizeBytes;

        public Row(String documentId, String displayName, String mimeType, Long sizeBytes) {
            this.documentId = documentId;
            this.displayName = displayName;
            this.mimeType = mimeType;
            this.sizeBytes = sizeBytes;
        }
    }

    private static final String[] CHILD_COLUMNS = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
    };

    private static volatile String mode = Mode.NORMAL;
    private static volatile List<Row> rows = Collections.emptyList();
    private static volatile Uri lastQueryUri;
    private static volatile byte[] imageBytes = new byte[0];
    private static volatile byte[] archiveBytes = new byte[0];
    private static volatile String imageMimeType = "image/png";
    private static volatile CountDownLatch queryStarted = new CountDownLatch(1);
    private static volatile CountDownLatch cancellationObserved = new CountDownLatch(1);

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, Bundle queryArgs,
                        CancellationSignal cancellationSignal) {
        return respond(uri, projection, cancellationSignal);
    }

    @SuppressWarnings("deprecation")
    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return respond(uri, projection, null);
    }

    private Cursor respond(Uri uri, String[] projection, CancellationSignal cancellationSignal) {
        lastQueryUri = uri;
        if (Mode.NULL_CURSOR.equals(mode)) return null;

        if ("archive".equals(uri.getLastPathSegment())) {
            String[] columns = projection == null
                    ? new String[] { DocumentsContract.Document.COLUMN_DISPLAY_NAME }
                    : projection.clone();
            MatrixCursor cursor = new MatrixCursor(columns);
            Object[] values = new Object[columns.length];
            for (int index = 0; index < columns.length; index++) {
                if (DocumentsContract.Document.COLUMN_DISPLAY_NAME.equals(columns[index])) {
                    values[index] = "fixture.cbz";
                }
            }
            cursor.addRow(values);
            return cursor;
        }

        if ("children".equals(uri.getLastPathSegment())) {
            if (Mode.THROW.equals(mode)) {
                throw new IllegalStateException("simulated SAF provider failure");
            }
            if (Mode.MISSING_REQUIRED_COLUMNS.equals(mode)) {
                return new MatrixCursor(new String[] {
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE
                });
            }
            if (Mode.BLOCK_UNTIL_CANCELLED.equals(mode)) {
                queryStarted.countDown();
                if (cancellationSignal == null) {
                    throw new IllegalStateException(
                            "ContentResolver did not forward the cancellation signal");
                }
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!cancellationSignal.isCanceled() && System.nanoTime() < deadline) {
                    try {
                        Thread.sleep(5L);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new OperationCanceledException("Provider query interrupted");
                    }
                }
                if (!cancellationSignal.isCanceled()) {
                    throw new AssertionError(
                            "CancellationSignal was not forwarded to the provider");
                }
                cancellationObserved.countDown();
                cancellationSignal.throwIfCanceled();
                throw new OperationCanceledException("Expected cancellation");
            }
            if (!Mode.NORMAL.equals(mode)) {
                throw new IllegalStateException("Unknown SAF test provider mode: " + mode);
            }

            String[] columns = projection == null ? CHILD_COLUMNS : projection.clone();
            MatrixCursor cursor = new MatrixCursor(columns);
            for (Row row : rows) {
                Object[] values = new Object[columns.length];
                for (int index = 0; index < columns.length; index++) {
                    String column = columns[index];
                    if (DocumentsContract.Document.COLUMN_DOCUMENT_ID.equals(column)) {
                        values[index] = row.documentId;
                    } else if (DocumentsContract.Document.COLUMN_DISPLAY_NAME.equals(column)) {
                        values[index] = row.displayName;
                    } else if (DocumentsContract.Document.COLUMN_MIME_TYPE.equals(column)) {
                        values[index] = row.mimeType;
                    } else if (DocumentsContract.Document.COLUMN_SIZE.equals(column)) {
                        values[index] = row.sizeBytes;
                    }
                }
                cursor.addRow(values);
            }
            return cursor;
        }

        String[] columns = projection == null
                ? new String[] { DocumentsContract.Document.COLUMN_DISPLAY_NAME }
                : projection.clone();
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] values = new Object[columns.length];
        for (int index = 0; index < columns.length; index++) {
            if (DocumentsContract.Document.COLUMN_DISPLAY_NAME.equals(columns[index])) {
                values[index] = ROOT_NAME;
            }
        }
        cursor.addRow(values);
        return cursor;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("configure_image".equals(method)) {
            byte[] incoming = extras == null ? null : extras.getByteArray("image_bytes");
            imageBytes = incoming == null ? new byte[0] : incoming.clone();
            imageMimeType = arg == null ? "image/png" : arg;
            return new Bundle();
        }
        if ("configure_archive".equals(method)) {
            byte[] incoming = extras == null ? null : extras.getByteArray("archive_bytes");
            archiveBytes = incoming == null ? new byte[0] : incoming.clone();
            return new Bundle();
        }
        if ("reset".equals(method)) {
            resetState();
            return new Bundle();
        }
        if ("configure".equals(method)) {
            String requestedMode = arg == null ? Mode.NORMAL : arg;
            if (!Mode.NORMAL.equals(requestedMode)
                    && !Mode.NULL_CURSOR.equals(requestedMode)
                    && !Mode.THROW.equals(requestedMode)
                    && !Mode.MISSING_REQUIRED_COLUMNS.equals(requestedMode)
                    && !Mode.BLOCK_UNTIL_CANCELLED.equals(requestedMode)) {
                throw new IllegalArgumentException("Unknown SAF test provider mode: " + requestedMode);
            }
            mode = requestedMode;
            ArrayList<String> ids = extras == null ? null : extras.getStringArrayList("ids");
            ArrayList<String> names = extras == null ? null : extras.getStringArrayList("names");
            ArrayList<String> mimes = extras == null ? null : extras.getStringArrayList("mimes");
            long[] sizes = extras == null ? null : extras.getLongArray("sizes");
            List<Row> configuredRows = new ArrayList<>();
            if (ids != null) {
                for (int index = 0; index < ids.size(); index++) {
                    String name = names != null && index < names.size()
                            ? names.get(index) : "Untitled item";
                    String mime = mimes != null && index < mimes.size()
                            ? mimes.get(index) : null;
                    if (mime != null && mime.isEmpty()) mime = null;
                    Long size = sizes != null && index < sizes.length && sizes[index] >= 0L
                            ? sizes[index] : null;
                    configuredRows.add(new Row(ids.get(index), name, mime, size));
                }
            }
            rows = configuredRows;
            return new Bundle();
        }
        if ("await_query_started".equals(method)) return awaitLatch(queryStarted, arg);
        if ("await_cancellation".equals(method)) return awaitLatch(cancellationObserved, arg);
        if ("last_query_uri".equals(method)) {
            Bundle result = new Bundle();
            result.putString("uri", lastQueryUri == null ? null : lastQueryUri.toString());
            return result;
        }
        throw new IllegalArgumentException("Unknown test provider call: " + method);
    }

    private static Bundle awaitLatch(CountDownLatch latch, String timeout) {
        Bundle result = new Bundle();
        long timeoutMillis = 5_000L;
        if (timeout != null) {
            try {
                timeoutMillis = Long.parseLong(timeout);
            } catch (NumberFormatException ignored) {
                // Retain the bounded default timeout.
            }
        }
        try {
            result.putBoolean("ready", latch.await(timeoutMillis, TimeUnit.MILLISECONDS));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            result.putBoolean("ready", false);
        }
        return result;
    }

    private static void resetState() {
        java.util.Arrays.fill(imageBytes, (byte) 0);
        imageBytes = new byte[0];
        java.util.Arrays.fill(archiveBytes, (byte) 0);
        archiveBytes = new byte[0];
        imageMimeType = "image/png";
        mode = Mode.NORMAL;
        rows = Collections.emptyList();
        lastQueryUri = null;
        queryStarted = new CountDownLatch(1);
        cancellationObserved = new CountDownLatch(1);
    }

    @Override
    public String getType(Uri uri) {
        if ("image".equals(uri.getLastPathSegment())) return imageMimeType;
        if ("archive".equals(uri.getLastPathSegment())) return "application/vnd.comicbook+zip";
        return "vnd.android.document/directory";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        boolean archive = "archive".equals(uri.getLastPathSegment());
        boolean image = "image".equals(uri.getLastPathSegment());
        if ((!image && !archive) || !"r".equals(mode)) {
            throw new FileNotFoundException("Unknown read-only test document");
        }
        final byte[] snapshot = (archive ? archiveBytes : imageBytes).clone();
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            Thread writer = new Thread(() -> {
                try (FileOutputStream output = new FileOutputStream(pipe[1].getFileDescriptor())) {
                    output.write(snapshot);
                } catch (IOException ignored) {
                    // The reader may close early when decoding fails or is cancelled.
                } finally {
                    java.util.Arrays.fill(snapshot, (byte) 0);
                }
            }, "fake-saf-image-writer");
            writer.start();
            return pipe[0];
        } catch (IOException failure) {
            throw new FileNotFoundException(failure.getMessage());
        }
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only test provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only test provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only test provider");
    }
}
