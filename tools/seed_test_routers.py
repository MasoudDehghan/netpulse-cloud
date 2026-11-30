#!/usr/bin/env python3
"""Register fictional routers through the local NetPulse REST API.

Standard library only. Does not bypass authentication or touch the database directly.
"""
from __future__ import annotations

import argparse
import getpass
import json
import sys
import uuid
from dataclasses import dataclass
from urllib import error, parse, request

VENDORS = ("CISCO_IOS_XE", "CISCO_NX_OS", "JUNIPER_JUNOS", "NOKIA_SROS", "HUAWEI_VRP", "ARISTA_EOS")
REGIONS = ("NL-Drenthe", "NL-Flevoland", "NL-Friesland", "NL-Gelderland", "NL-Groningen", "NL-Limburg",
           "NL-North-Brabant", "NL-North-Holland", "NL-Overijssel", "NL-South-Holland", "NL-Utrecht", "NL-Zeeland")
STATUSES = ("HEALTHY", "DEGRADED", "UNREACHABLE", "MAINTENANCE", "PROVISIONING")


@dataclass(frozen=True)
class SeedResult:
    created: int
    conflicts: int
    updated: int = 0
    failure: str | None = None


def validate_plan(start: int, count: int) -> None:
    if start < 1 or count < 1 or count > 1000 or start + count - 1 > 10000:
        raise ValueError("start must be >= 1, count 1..1000, and last index <= 10000")


def device_for(number: int) -> dict[str, str]:
    if not 1 <= number <= 10000:
        raise ValueError("router index must be in 1..10000")
    offset = number - 1
    return {
        "hostname": f"lab-router-{number:04d}.local",
        # Fictional inventory values; this tool never connects to these addresses.
        "managementIp": f"10.250.{offset // 254}.{offset % 254 + 1}",
        "vendor": VENDORS[offset % len(VENDORS)],
        "region": REGIONS[offset % len(REGIONS)],
        "firmwareVersion": "lab-1.0",
    }


def local_api_endpoint(base_url: str) -> str:
    try:
        url = parse.urlsplit(base_url)
        port = url.port  # Forces validation of the port.
    except ValueError as exc:
        raise ValueError("invalid base URL or port") from exc
    if (url.scheme not in ("http", "https") or url.hostname not in ("localhost", "127.0.0.1", "::1")
            or url.username is not None or url.password is not None
            or url.path not in ("", "/") or url.query or url.fragment):
        raise ValueError("base URL must be a local HTTP(S) origin, e.g. http://localhost:8080")
    if port is not None and not 1 <= port <= 65535:
        raise ValueError("port must be in 1..65535")
    return base_url.rstrip("/") + "/api/v1/devices"


class NoRedirect(request.HTTPRedirectHandler):
    # Never forward an Authorization header to an unexpected redirect target.
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def target_status(number: int) -> str:
    return STATUSES[(number - 1) % len(STATUSES)]


def seed(endpoint: str, token: str, start: int, count: int, mixed_states: bool = True) -> SeedResult:
    validate_plan(start, count)
    # Ignore proxy environment settings and redirects: keep the token local.
    opener = request.build_opener(request.ProxyHandler({}), NoRedirect())
    created = conflicts = updated = 0
    headers = {"Content-Type": "application/json", "Accept": "application/json", "Authorization": "Bearer " + token}
    for number in range(start, start + count):
        device = device_for(number)
        print(device)
        desired = target_status(number) if mixed_states else "PROVISIONING"
        req = request.Request(endpoint, data=json.dumps(device).encode("utf-8"), method="POST", headers=headers)
        phase = "POST"
        try:
            with opener.open(req, timeout=10) as response:
                if response.status != 201:
                    return SeedResult(created, conflicts, updated, f"Unexpected HTTP {response.status} at {device['hostname']}")
                # Count immediately: creation happened even if parsing or updating later fails.
                created += 1
                if desired != "PROVISIONING":
                    try:
                        payload = json.load(response)
                        router_id = str(uuid.UUID(str(payload["id"])))
                    except (KeyError, ValueError, TypeError, UnicodeDecodeError):
                        return SeedResult(created, conflicts, updated, f"Created {device['hostname']}, but the response has no valid UUID; status not updated")
                else:
                    response.read()
            if desired != "PROVISIONING":
                phase = "PATCH"
                patch = request.Request(f"{endpoint}/{router_id}/status",
                                        data=json.dumps({"status": desired}).encode("utf-8"), method="PATCH", headers=headers)
                with opener.open(patch, timeout=10) as response:
                    if response.status != 200:
                        return SeedResult(created, conflicts, updated, f"Created {device['hostname']}; status PATCH returned HTTP {response.status}")
                    try:
                        patched = json.load(response)
                    except (ValueError, UnicodeDecodeError):
                        return SeedResult(created, conflicts, updated, f"Created {device['hostname']}; cannot verify the status PATCH response")
                    if not isinstance(patched, dict) or patched.get("status") != desired or str(patched.get("id")) != router_id:
                        return SeedResult(created, conflicts, updated, f"Created {device['hostname']}; status PATCH response did not match the requested device and state")
                updated += 1
            print(f"Created: {device['hostname']} ({device['managementIp']}) | {device['vendor']} | {device['region']} | {desired}")
        except error.HTTPError as exc:
            code = exc.code
            exc.close()
            # A conflict is harmless only for POST; never treat a failed PATCH as a skipped device.
            if phase == "POST" and code == 409:
                conflicts += 1
                print(f"Conflict: {device['hostname']} ({device['managementIp']}); existing device not changed")
                continue
            if code == 401:
                reason = "HTTP 401: token missing, invalid or expired; sign in again as admin"
            elif code == 403:
                reason = "HTTP 403: the token lacks the ADMIN role"
            elif code in (404, 405) and phase == "PATCH":
                reason = f"Created {device['hostname']}, but status PATCH is unavailable (HTTP {code}); check your local endpoint"
            else:
                reason = f"HTTP {code} at {device['hostname']}; stopped without retrying"
            return SeedResult(created, conflicts, updated, reason)
        except (error.URLError, OSError, TimeoutError) as exc:
            return SeedResult(created, conflicts, updated, f"Local API request failed at {device['hostname']} ({type(exc).__name__})")
    return SeedResult(created, conflicts, updated)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Add fictional routers to a LOCAL NetPulse backend.")
    parser.add_argument("--count", type=int, default=10, help="number of routers (default 10, maximum 1000)")
    parser.add_argument("--start", type=int, default=1, help="first router number (default 1)")
    parser.add_argument("--base-url", default="http://localhost:8080", help="local API origin (default http://localhost:8080)")
    parser.add_argument("--dry-run", action="store_true", help="show sample payloads without requiring a token or changing data")
    parser.add_argument("--provisioning-only", action="store_true", help="do not call the status PATCH endpoint")
    args = parser.parse_args(argv)
    try:
        validate_plan(args.start, args.count)
        endpoint = local_api_endpoint(args.base_url)
    except ValueError as exc:
        parser.error(str(exc))
    last = args.start + args.count - 1
    print(f"Target: {endpoint}\nRouters: {args.count}, numbers {args.start}..{last}")
    if args.dry_run:
        print("Dry run — no requests sent. Status mix:", "PROVISIONING only" if args.provisioning_only else ", ".join(STATUSES))
        print("First payload:")
        print(json.dumps(device_for(args.start), indent=2))
        print("Target status:", "PROVISIONING" if args.provisioning_only else target_status(args.start))
        if last != args.start:
            print("Last payload:")
            print(json.dumps(device_for(last), indent=2))
            print("Target status:", "PROVISIONING" if args.provisioning_only else target_status(last))
        return 0
    try:
        token = getpass.getpass("Paste the local ADMIN access token (input hidden): ").strip()
    except (EOFError, KeyboardInterrupt):
        print("\nCancelled.", file=sys.stderr)
        return 1
    if not token or any(c.isspace() for c in token) or token.lower().startswith("bearer"):
        print("Enter only the access token, without 'Bearer ' or whitespace.", file=sys.stderr)
        return 1
    result = seed(endpoint, token, args.start, args.count, mixed_states=not args.provisioning_only)
    print(f"Summary: created={result.created}, statuses_updated={result.updated}, conflicts={result.conflicts}")
    if result.conflicts:
        print("A conflict means the hostname OR IP is already in use; existing data was not verified or changed.")
    if result.failure:
        print("Stopped: " + result.failure, file=sys.stderr)
        print("Earlier successful requests remain in the database; there is no batch rollback.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
