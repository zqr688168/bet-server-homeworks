package betserver.session;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

public final class SessionManager {
    private static final long SESSION_TTL_MILLIS = 10L * 60L * 1000L;
    private static final int SESSION_KEY_LEN = 7;

    private final SecureRandom random = new SecureRandom();

    private final ConcurrentHashMap<Integer, SessionRecord> byCustomer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, SessionRecord> byKey = new ConcurrentHashMap<>();

    private final ScheduledExecutorService cleaner;

    public String getOrCreateSessionKey(int customerId) {
        long now = System.currentTimeMillis();

        SessionRecord existing = byCustomer.get(customerId);
        if (existing != null && existing.expiresAtMillis > now) {
            return existing.sessionKey;
        }

        synchronized (getLockForCustomer(customerId)) {
            existing = byCustomer.get(customerId);
            if (existing != null && existing.expiresAtMillis > now) {
                return existing.sessionKey;
            }

            if (existing != null) {
                byKey.remove(existing.sessionKey, existing);
            }

            String sessionKey;
            for (;;) {
                sessionKey = generateSessionKey();
                SessionRecord record = new SessionRecord(customerId, sessionKey, now + SESSION_TTL_MILLIS);
                if (byKey.putIfAbsent(sessionKey, record) == null) {
                    byCustomer.put(customerId, record);
                    break;
                }
            }
            return sessionKey;
        }
    }

    public SessionRecord validate(String sessionKey) {
        if (sessionKey == null) return null;
        SessionRecord record = byKey.get(sessionKey);
        if (record == null) return null;

        long now = System.currentTimeMillis();
        if (record.expiresAtMillis <= now) {
            synchronized (getLockForCustomer(record.customerId)) {
                byKey.remove(sessionKey, record);
                byCustomer.remove(record.customerId, record);
            }
            return null;
        }
        return record;
    }

    private final Object[] locks = new Object[1024];

    public SessionManager() {
        for (int i = 0; i < locks.length; i++) locks[i] = new Object();
        this.cleaner = Executors.newSingleThreadScheduledExecutor(daemonFactory("session-cleaner"));
        this.cleaner.scheduleAtFixedRate(this::cleanupExpired, 1, 1, TimeUnit.MINUTES);
    }

    private Object getLockForCustomer(int customerId) {
        int idx = Math.floorMod(customerId, locks.length);
        return locks[idx];
    }

    private String generateSessionKey() {
        final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        char[] out = new char[SESSION_KEY_LEN];
        for (int i = 0; i < out.length; i++) {
            out[i] = alphabet.charAt(random.nextInt(alphabet.length()));
        }
        return new String(out);
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        for (var e : byKey.entrySet()) {
            String key = e.getKey();
            SessionRecord record = e.getValue();
            if (record.expiresAtMillis > now) continue;
            synchronized (getLockForCustomer(record.customerId)) {
                byKey.remove(key, record);
                byCustomer.remove(record.customerId, record);
            }
        }
    }

    private static ThreadFactory daemonFactory(String name) {
        return r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        };
    }

    public static final class SessionRecord {
        public final int customerId;
        public final String sessionKey;
        public final long expiresAtMillis;

        public SessionRecord(int customerId, String sessionKey, long expiresAtMillis) {
            this.customerId = customerId;
            this.sessionKey = Objects.requireNonNull(sessionKey);
            this.expiresAtMillis = expiresAtMillis;
        }
    }
}
