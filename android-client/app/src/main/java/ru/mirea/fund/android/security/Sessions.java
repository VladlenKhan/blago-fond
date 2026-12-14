package ru.mirea.fund.android.security;

import ru.mirea.fund.android.model.FundModels.Tokens;
import ru.mirea.fund.android.model.FundModels.User;

public final class Sessions {
    public interface RefreshStorage {
        String read();
        void write(String token);
        void clear();
    }

    private final RefreshStorage storage;
    private String access;
    private User user;
    private long identity;

    public Sessions(RefreshStorage storage) { this.storage = storage; }

    public synchronized String access() { return access; }
    public synchronized User user() { return user; }
    public synchronized long identity() { return identity; }
    public synchronized String refresh() { return storage.read(); }

    public synchronized void replace(Tokens tokens, boolean newIdentity) {
        storage.write(tokens.refreshToken);
        access = tokens.accessToken;
        user = tokens.user;
        if (newIdentity) identity++;
    }

    public synchronized void profile(User latest) { user = latest; }

    public synchronized void clear() {
        access = null;
        user = null;
        identity++;
        storage.clear();
    }
}
