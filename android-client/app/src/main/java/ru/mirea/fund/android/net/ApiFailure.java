package ru.mirea.fund.android.net;

import java.io.IOException;

public final class ApiFailure extends IOException {
    public final int status;
    public final String correlationId;

    public ApiFailure(int status, String message, String correlationId) {
        super(message);
        this.status = status;
        this.correlationId = correlationId;
    }
}
