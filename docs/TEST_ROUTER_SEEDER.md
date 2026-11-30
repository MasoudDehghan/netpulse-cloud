# Add Fictional Test Routers

`tools/seed_test_routers.py` registers sample devices through the local `POST /api/v1/devices` endpoint and, by default, calls your status-update endpoint for a mix of states. It requires an **ADMIN access token** and uses the same API validation and authorization as other clients. It never connects to the fictional IP addresses and does not write directly to the database.

**Important:** The shared workspace doesn't contain your Week 1 PATCH implementation. The mixed-state seeder expects your local `PATCH /api/v1/devices/{deviceId}/status` to accept `{ "status": "HEALTHY" }` and return HTTP 200 with the device's `id` and updated `status` in JSON. Merge the new vendor entries into your existing local contract and domain enum without overwriting your PATCH changes, run `mvnw generate-sources` locally, and restart the backend before seeding. If your endpoint has a different request/response shape, adjust the seeder first. You can use `--provisioning-only` to avoid PATCH.

## Prerequisites

- Python 3.10 or newer (standard library only).
- Local PostgreSQL, Keycloak and backend running. To obtain an admin access token with the existing UI, also start Angular as described in [Week 4](WEEK_4_WORKBOOK.md).
- Use only a disposable local test environment. Do not use actual router names or addresses.

On Windows, from the repository root, preview without changing anything:

```cmd
py -3 tools\seed_test_routers.py --count 10 --dry-run
```

On Linux/macOS use `python3 tools/seed_test_routers.py --count 10 --dry-run`.

## Obtain a local admin access token

1. Open **http://localhost:4200/** and sign in as the local **admin** account. (See the Week 4 workbook for the development-only credentials.)
2. Open the browser's developer tools, select **Console**, and run this on the Angular page:

   ```js
   copy(sessionStorage.getItem('access_token'))
   ```

   In browsers where `copy` is available, this copies the token to your clipboard without printing it. If you are already signed in as the operator, sign out first.
3. Run the command below in a local terminal, paste the token when prompted and press Enter. **Do not type `Bearer`** before it.

   ```cmd
   py -3 tools\seed_test_routers.py --count 10
   ```

   The terminal normally hides input. If your terminal reports that input may be echoed, cancel and use a proper interactive terminal. Do not share or commit tokens; clear your clipboard when finished. Browser developer tools may warn against pasting scripts—only run commands you understand.
4. Refresh the Angular dashboard and choose `ALL`. New devices are initially registered as `PROVISIONING`, then the utility updates them to a mix of states using your local status endpoint. It does not create telemetry or communicate with routers.

Access tokens expire. If you receive **401**, sign in again and copy a fresh admin access token. **403** means the token lacks the `ADMIN` role.

## Options and behavior

```cmd
py -3 tools\seed_test_routers.py --count 25 --start 11
```

- `--count`: number of routers to attempt, default **10**, maximum **1,000** per run.
- `--start`: first deterministic index, default **1**. Last index may not exceed 10,000.
- `--base-url`: local origin only, default `http://localhost:8080`. Example: `--base-url http://localhost:8081`.
- `--dry-run`: print the first and last generated payload and target states, without sending requests or asking for a token.
- `--provisioning-only`: create devices without calling the status endpoint.

Router names, fictional `10.250.x.x` addresses, 12 Dutch province labels and six router vendor/platform values (Cisco IOS XE, Cisco NX-OS, Juniper, Nokia SR OS, Huawei VRP and Arista EOS) are generated deterministically. Target states cycle through `HEALTHY`, `DEGRADED`, `UNREACHABLE`, `MAINTENANCE` and `PROVISIONING`. Locations are labels, not physical devices.

Reusing an index usually produces an HTTP **409 conflict**, which the utility reports and skips. A conflict may also mean an IP address is already used by a different device: the utility does **not** check that existing data matches the intended router. It never modifies or deletes an existing device. It only sends status updates for devices successfully created in the current run.

The utility sends one request at a time and stops on the first non-conflict error. Registration and status updates are separate API calls: if PATCH fails, the newly created device can remain `PROVISIONING` and earlier registrations persist; the batch is **not transactional**. Fix the endpoint and update that device manually or use unused indices—reruns skip existing devices and won't repair their states. It refuses remote origins and redirects to avoid accidentally sending your token to a different server. A successful result with conflicts means all requests either created a device or received 409—not that the existing data was verified.

To run the utility's tests without a database, Keycloak or additional packages:

```cmd
py -3 -m unittest discover -s tools -p "test_*.py" -v
```

Those tests use a local fake HTTP server; they do not replace a full integration test against your running NetPulse backend.
