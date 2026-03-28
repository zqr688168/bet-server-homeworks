# Bet server (JDK HttpServer)

Local development targets **JDK 17** — use that `javac` / `java` when building and running from source.

**Windows:** `build.bat` then `run.bat` (default port 8001, or `run.bat 9000`).

**Linux / macOS:** `chmod +x build.sh run.sh` once, then `./build.sh` and `./run.sh` (or `./run.sh 9000`). Same jar name in the project root.

Endpoints (same as the handout):

- `GET /<customerid>/session` — session key, 10 min TTL, same key while valid
- `POST /<betofferid>/stake?sessionkey=...` — body is integer stake; empty 200. Bad session → still 200 but stake ignored. Negative stake → 400. Junk in path/body → 400; unknown URL → 404.
- `GET /<betofferid>/highstakes` — up to 20 lines `customer=stake`, comma-separated, stake descending; ties broken by lower customer id first

### curl (start the server first; default port `8001`)

```bash
# Session key for customer 1234 (single line of text)
curl -s http://localhost:8001/1234/session

# Stake 4500 on offer 888 using the key from the previous call
KEY=$(curl -s http://localhost:8001/1234/session)
curl -s -X POST \
  "http://localhost:8001/888/stake?sessionkey=${KEY}" \
  -H "Content-Type: text/plain; charset=utf-8" \
  --data-binary "4500"

# High stakes CSV for offer 888 (e.g. 1234=4500,...)
curl -s http://localhost:8001/888/highstakes
```

If the server listens on another port (e.g. `9000`), replace `8001` in the URLs. On Windows PowerShell, call `curl.exe` so it is not aliased to `Invoke-WebRequest`.

Implementation notes:

Packages: `betserver` (entry), `betserver.http` (`ApiHandler`), `betserver.session` (`SessionManager`), `betserver.stakes` (`BetStakeRepository`).

Memory only (`ConcurrentHashMap`), thread pool on the server, striping in `SessionManager` when minting keys so two threads don’t create two sessions for one customer. Per offer we keep each customer’s **max** stake; `highstakes` takes top 20 with a small heap so we don’t sort the whole map.

Expired sessions drop out of the session maps; stakes stay.
