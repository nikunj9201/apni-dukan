# API implementation gaps and verification limits

This file distinguishes absent controller routes from backend features present only as services, schedulers, events or integrations. The Postman collection includes no guessed route.

## Planned features with no exposed controller endpoint found
- Change password while authenticated (not present in `AuthController`; password reset by OTP is implemented).
- Notification inbox, mark-read, and email-notification management APIs (notification dispatch/logging is internal).
- Customer account deletion-request endpoint (admin can list the corresponding account status; no customer route to create a deletion request was found).
- Shop holidays and dedicated operating-hours CRUD endpoints (operating hours are included in shop create/update payloads).
- Bulk product upload endpoint.
- Coupon redemption/validation endpoint; admin coupon CRUD/status exists.
- Public/admin commission and settlement mutation/trigger endpoints; admin listing/reporting exists, while external settlement operations remain provider/service-level.
- Standalone payment verify, customer payment-history, and general refund endpoints; order payment session/status and admin refund/reconcile are implemented.
- Admin product, order mutation, and settings endpoints; current admin order APIs are read/export and shop/user/payment operations are limited to listed controller routes.
- Explicit low-stock alert query/list API; stock alert delivery is internal.

## External integrations and incomplete runtime verification
- Cashfree online checkout, webhook callbacks, refunds/reconciliation and vendor mappings require provider credentials/configuration; webhook signature requires the provider signature secret and a known order.
- Gmail SMTP is needed to exercise OTP/email delivery; email notification APIs do not exist.
- Cloudflare R2 or a configured image backend is needed for image upload/delete; image storage defaults disabled.
- Database integration tests use Testcontainers and were skipped when Docker was unavailable. The local backend was previously started against local MySQL 8 and `/actuator/health` returned UP; this does not exercise all endpoints.
- No authenticated CRUD flow was executed as part of collection generation. The code/source contract, not live API execution, underpins request and role documentation.
- Springdoc/OpenAPI is configurable and disabled in production unless enabled; Actuator health is infrastructure, not a controller route in the inventory.

## Documentation notes

Some response DTOs contain nested DTOs; their field names/types are declared in source. Spring Data pages use framework serialization rather than a project-defined page wrapper. Fields omitted from validation annotations may still have service-level rules; see collection descriptions and code for those rules. The controller inventory includes only distinct method/path pairs from controller mappings.
