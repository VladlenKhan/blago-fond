package ru.mirea.fund.android.net;

import com.google.gson.Gson;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ru.mirea.fund.android.model.FundModels.*;
import ru.mirea.fund.android.security.Sessions;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class FundClient {
    public final Sessions sessions;
    public final FundApi api;
    private final FundApi auth;
    private final Gson gson = new Gson();

    public FundClient(String baseUrl, Sessions sessions) {
        this.sessions = sessions;
        OkHttpClient transport = new OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .callTimeout(50, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(chain -> chain.proceed(chain.request().newBuilder()
                        .header("X-Correlation-ID", UUID.randomUUID().toString()).build()))
                .build();
        auth = retrofit(baseUrl, transport);
        api = retrofit(baseUrl, transport.newBuilder()
                .addInterceptor(chain -> {
                    Request request;
                    synchronized (sessions) {
                        Request.Builder builder = chain.request().newBuilder()
                                .tag(SessionIdentity.class, new SessionIdentity(sessions.identity()));
                        String access = sessions.access();
                        if (access != null) builder.header("Authorization", "Bearer " + access);
                        request = builder.build();
                    }
                    return chain.proceed(request);
                }).authenticator((route, response) -> {
                    if (response.priorResponse() != null) return null;
                    Request previous = response.request();
                    SessionIdentity binding = previous.tag(SessionIdentity.class);
                    synchronized (sessions) {
                        if (binding == null || binding.value != sessions.identity() || sessions.access() == null) return null;
                        String current = "Bearer " + sessions.access();
                        if (current.equals(previous.header("Authorization"))) {
                            try {
                                if (!refresh(false)) return null;
                            } catch (IOException | RuntimeException failure) {
                                return null;
                            }
                        }
                        return previous.newBuilder().header("Authorization", "Bearer " + sessions.access()).build();
                    }
                }).build());
    }

    public boolean restore() throws IOException {
        synchronized (sessions) {
            if (sessions.user() != null) return true;
            return refresh(true);
        }
    }

    public void login(String email, String password) throws IOException {
        synchronized (sessions) {
            sessions.replace(call(auth.login(new Login(email, password))), true);
        }
    }

    public void changePassword(String before, String after) throws IOException {
        synchronized (sessions) {
            Tokens updated = call(api.password(Map.of("currentPassword", before, "newPassword", after)));
            sessions.replace(updated, false);
        }
    }

    public void logout() throws IOException {
        synchronized (sessions) {
            try {
                String refresh = sessions.refresh();
                if (refresh != null) {
                    if (sessions.access() == null) {
                        if (!refresh(false)) return;
                    }
                    try {
                        sendLogout(sessions.refresh());
                    } catch (ApiFailure failure) {
                        if (failure.status != 401 || !refresh(false)) throw failure;
                        sendLogout(sessions.refresh());
                    }
                }
            } finally {
                sessions.clear();
            }
        }
    }

    private void sendLogout(String refresh) throws IOException {
        // Set the token explicitly on the non-refreshing client so the logout body and JWT stay in sync.
        call(auth.logout("Bearer " + sessions.access(), Map.of("refreshToken", refresh)));
    }

    private FundApi retrofit(String url, OkHttpClient client) {
        return new Retrofit.Builder().baseUrl(url).client(client)
                .addConverterFactory(GsonConverterFactory.create(gson)).build().create(FundApi.class);
    }

    private boolean refresh(boolean newIdentity) throws IOException {
        String value = sessions.refresh();
        if (value == null) {
            if (sessions.access() != null) sessions.clear();
            return false;
        }
        try {
            sessions.replace(call(auth.refresh(Map.of("refreshToken", value))), newIdentity);
            return true;
        } catch (IOException | RuntimeException failure) {
            sessions.clear();
            throw failure;
        }
    }

    public <T> T call(Call<T> call) throws IOException {
        Response<T> response = call.execute();
        if (response.isSuccessful()) return response.body();
        ApiError details = null;
        try (ResponseBody body = response.errorBody()) {
            if (body != null) details = gson.fromJson(body.charStream(), ApiError.class);
        } catch (RuntimeException ignored) {
            // Gateways may provide an HTML response.
        }
        int status = response.code();
        String message = details == null || details.message == null ? "Ошибка сервера HTTP " + status : details.message;
        if (details != null && details.fields != null && !details.fields.isEmpty()) {
            message += "\n" + String.join("\n", details.fields.values());
        }
        String id = details == null ? response.headers().get("X-Correlation-ID") : details.correlationId;
        throw new ApiFailure(status, message, id);
    }

    private static final class SessionIdentity {
        final long value;

        SessionIdentity(long value) { this.value = value; }
    }
}
