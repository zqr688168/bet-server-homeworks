package betserver.session;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionManager {
    private static final long SESSION_TTL_MILLIS = 10L * 60L * 1000L;
    private static final int SESSION_KEY_LEN = 7;

    private final SecureRandom random = new SecureRandom();

    private final ConcurrentHashMap<Integer, SessionRecord> byCustomer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, SessionRecord> byKey = new ConcurrentHashMap<>();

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
                if (byKey.putIfAbsent(sessionKey, new SessionRecord(customerId, sessionKey, now + SESSION_TTL_MILLIS)) == null) {
                    break;
                }
            }

            SessionRecord record = byKey.get(sessionKey);
            byCustomer.put(customerId, record);
            return sessionKey;
        }
    }

    public SessionRecord validate(String sessionKey) {
        if (sessionKey == null) return null;
        SessionRecord record = byKey.get(sessionKey);
        if (record == null) return null;

        long now = System.currentTimeMillis();
        if (record.expiresAtMillis <= now) {
            byKey.remove(sessionKey, record);
            byCustomer.remove(record.customerId, record);
            return null;
        }
        return record;
    }

    private final Object[] locks = new Object[1024];

    public SessionManager() {
        for (int i = 0; i < locks.length; i++) locks[i] = new Object();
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
