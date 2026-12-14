package ru.mirea.fund.android.util;

import android.content.ContentResolver;
import android.net.Uri;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class CsvFiles {
    private static final int LIMIT = 512 * 1024;

    private CsvFiles() {}

    public static MultipartBody.Part upload(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream input = resolver.openInputStream(uri);
             ByteArrayOutputStream result = new ByteArrayOutputStream()) {
            if (input == null) throw new IOException("Не удалось открыть выбранный файл");
            copy(input, result, LIMIT);
            return MultipartBody.Part.createFormData("file", "donations.csv",
                    RequestBody.create(result.toByteArray(), MediaType.get("text/csv")));
        }
    }

    public static void save(ContentResolver resolver, Uri uri, ResponseBody body) throws IOException {
        try (ResponseBody response = body; OutputStream output = resolver.openOutputStream(uri, "wt")) {
            if (output == null) throw new IOException("Не удалось открыть файл для записи");
            copy(response.byteStream(), output, Long.MAX_VALUE);
        }
    }

    private static void copy(InputStream input, OutputStream output, long limit) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > limit) throw new IOException("CSV должен занимать не более 512 КБ");
            output.write(buffer, 0, count);
        }
    }
}
