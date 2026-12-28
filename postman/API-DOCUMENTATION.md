# Apni Dukan Backend API

This reference describes controller endpoints implemented in the Java source. It is generated from controller mappings and request/response DTO declarations, not from assumptions about planned functionality. Import the Postman collection for ready-to-run requests and source-derived request examples.

## Base URL and authentication

Local base URL is `http://localhost:8080`; set `baseUrl` in the selected Postman environment. Protected endpoints use `Authorization: Bearer <JWT access token>`. Access tokens expire in 15 minutes; refresh tokens expire in 30 days. Login/refresh scripts save the actual `accessToken`, `refreshToken`, and `user.roles`-qualified token variable; the `user` object is the source DTO contract. Logout requires bearer authentication and returns 204.

Use the appropriate `customerToken`, `shopkeeperToken`, or `adminToken` variable by updating the collection Authorization token, or set `accessToken` to that value. Collection defaults to `accessToken`. Only active, email-verified users authenticate. Registration and OTP actions are rate-limited; OTP is valid for 5 minutes, with a 60-second resend cooldown and maximum 5 verification attempts.

## Role permissions

- **Public:** registration and password recovery/verification/login/refresh; public shop/product discovery and category reads; Cashfree webhook is publicly routed but requires a valid provider signature.
- **CUSTOMER:** own profile and addresses, cart, order placement/tracking/cancellation and order payment session/status.
- **SHOPKEEPER:** own profile/shops/images/products/inventory/orders/delivery updates/subscriptions. Shop and product ownership checks apply in addition to the role.
- **ADMIN:** users, shop approvals and operations, administrative reporting and financial records/refunds/reconciliation, categories, coupons, subscription plans and audit logs.
- **Authenticated, no fixed role:** `/api/v1/users/me` GET/PUT and `/api/v1/auth/logout`.

## Module documentation

The collection is grouped into the requested 14 modules. Each request description specifies exact method/path, auth and role, request DTO fields and constraints, query params, controller success status/response type, and important response field shapes when a response DTO is declared. Request samples use DTO component names/types and contain placeholders only. Empty modules are intentionally left empty; see API-IMPLEMENTATION-GAPS.md.

### Pagination and sorting

Paged endpoints use Spring Data `Page<T>`; page is zero-based, default 0, size default 20, maximum 100 where the service enforces paging. Query parameters and any controller defaults are listed in each request. Nearby shops support distance/nearest/name sorting; nearby products support distance/name/price; product management supports name/price; see per-request descriptions.

### Common errors and business rules

Errors use `ErrorResponse` fields `status`, `code`, `message`, `timestamp`, `errors`. Validation errors are HTTP 400 (`VALIDATION_FAILED`); data conflicts are HTTP 409 (`CONFLICT`); invalid credentials and unauthenticated access are HTTP 401; forbidden access is HTTP 403. Endpoint-specific `ApiException` statuses/codes can also occur.

A cart contains products from one shop only. Order placement uses the customer’s own address and cart, and validates shop/product availability, delivery radius, minimum order amount and stock. `paymentMethod` defaults to COD when omitted; online payment requires enabled Cashfree integration. Payment and subscription sessions require provider credentials; the Cashfree webhook verifies signature. Image uploads require a valid image under 5 MB and configured storage. Shop operational states require approval except CLOSED.

## Postman import

1. Import `Apni-Dukan-Complete-API.postman_collection.json` and one of the environment JSON files.
2. Select Local or Testing; configure `baseUrl` for your backend.
3. Register a test user, verify email using the OTP delivered to the configured mailbox, then login. Set the correct role-specific access token if testing a protected route.
4. Fill path ID variables and required example values. `email` and `otp` are intentionally blank environment placeholders; do not put production credentials or real OTPs in exported files.
5. Review each collection request description before running. Provider webhook, Cashfree payment, SMTP and R2 calls need configured external services.

Response examples are documented as DTO field/type contracts, not fabricated successful payloads. Runtime behavior was verified only where explicitly reported in the implementation report.
