#!/usr/bin/env bash
set -euo pipefail

BASE="${BASE:-http://localhost:8080}"
A="Authorization: Bearer demo-token-tenant-a"
B="Authorization: Bearer demo-token-tenant-b"
JSON="Content-Type: application/json"
RUN="$(date +%s)"
FAILED=0

check() { # description expected actual
  if [ "$2" = "$3" ]; then echo "  PASS  $1"; else echo "  FAIL  $1 (expected $2, got $3)"; FAILED=1; fi
}
status() { curl -s -o /dev/null -w "%{http_code}" "$@"; }
investigate() { # reference
  curl -s -X POST "$BASE/api/payment-investigations" -H "$A" -H "$JSON" \
    -d "{\"accountNumber\":\"ACC-1001\",\"paymentReference\":\"$1\"}"
}
create_case() { # key investigationId note  (prints body, then status on the last line)
  curl -s -w "\n%{http_code}" -X POST "$BASE/api/support-cases" -H "$A" -H "$JSON" \
    -H "Idempotency-Key: $1" -d "{\"investigationId\":\"$2\",\"note\":\"$3\"}"
}

echo "Accounts and tenant isolation"
check "tenant A reads ACC-1001" 200 "$(status -H "$A" "$BASE/api/accounts/ACC-1001")"
check "tenant A cannot read tenant B's ACC-2001" 404 "$(status -H "$A" "$BASE/api/accounts/ACC-2001")"
check "request without a token is rejected" 401 "$(status "$BASE/api/accounts/ACC-1001")"

echo "Investigation outcomes"
for pair in "PAY-OK-1001:APPLIED_WITH_TOKEN" "PAY-NOTOKEN-1001:APPLIED_NO_TOKEN" \
            "PAY-PENDING-1001:PENDING" "PAY-REVERSED-1001:REVERSED" \
            "PAY-MISSING-1001:NOT_FOUND" "PAY-DOWN-1001:PROVIDER_UNAVAILABLE" \
            "PAY-SLOW-1001:PROVIDER_UNAVAILABLE"; do
  ref="${pair%%:*}"; expected="${pair##*:}"
  actual="$(investigate "$ref" | sed -E 's/.*"outcome":"([A-Z_]+)".*/\1/')"
  check "$ref gives $expected" "$expected" "$actual"
done

echo "Support cases and idempotency"
INV="$(investigate "PAY-MISSING-$RUN" | sed -E 's/.*"investigationId":"([^"]+)".*/\1/')"
KEY="smoke-key-$RUN"
first="$(create_case "$KEY" "$INV" "smoke test")"
second="$(create_case "$KEY" "$INV" "smoke test")"
changed="$(create_case "$KEY" "$INV" "a different note")"
CASE_ID="$(echo "$first" | head -n1 | sed -E 's/.*"caseId":"([^"]+)".*/\1/')"
check "first create returns 201" 201 "$(echo "$first" | tail -n1)"
check "retry returns 200" 200 "$(echo "$second" | tail -n1)"
check "retry returns the same case" "$CASE_ID" \
  "$(echo "$second" | head -n1 | sed -E 's/.*"caseId":"([^"]+)".*/\1/')"
check "changed payload returns 409" 409 "$(echo "$changed" | tail -n1)"
check "tenant B cannot read tenant A's case" 404 "$(status -H "$B" "$BASE/api/support-cases/$CASE_ID")"

echo "Notification failure"
INV2="$(investigate "PAY-NOTIFYFAIL-$RUN" | sed -E 's/.*"investigationId":"([^"]+)".*/\1/')"
failed_notify="$(create_case "smoke-notify-$RUN" "$INV2" "notify fails")"
check "case is still created" 201 "$(echo "$failed_notify" | tail -n1)"
check "notification is marked FAILED" FAILED \
  "$(echo "$failed_notify" | head -n1 | sed -E 's/.*"notificationStatus":"([A-Z]+)".*/\1/')"

exit "$FAILED"