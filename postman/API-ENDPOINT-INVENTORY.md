# API endpoint inventory

Generated from 22 controller source files. 123 distinct controller route/method pairs were found. Actuator and optional OpenAPI infrastructure endpoints are not controller endpoints and are excluded.

| Module | Method | Endpoint | Authentication | Role | Implementation Status |
|---|---|---|---|---|---|
| Authentication & Authorization | POST | `/api/v1/auth/forgot-password` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/login` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/logout` | Required | Authenticated | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/refresh` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/register/customer` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/register/shopkeeper` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/resend-otp` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/reset-password` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/verify-email` | No | Public | Implemented |
| Authentication & Authorization | POST | `/api/v1/auth/verify-reset-otp` | No | Public | Implemented |
| Authentication & Authorization | GET | `/api/v1/users/me` | Required | Authenticated | Implemented |
| Authentication & Authorization | PUT | `/api/v1/users/me` | Required | Authenticated | Implemented |
| Customer Management | GET | `/api/v1/customers/me` | Required | CUSTOMER | Implemented |
| Customer Management | PUT | `/api/v1/customers/me` | Required | CUSTOMER | Implemented |
| Customer Management | GET | `/api/v1/customers/me/addresses` | Required | CUSTOMER | Implemented |
| Customer Management | POST | `/api/v1/customers/me/addresses` | Required | CUSTOMER | Implemented |
| Customer Management | DELETE | `/api/v1/customers/me/addresses/{addressId}` | Required | CUSTOMER | Implemented |
| Customer Management | GET | `/api/v1/customers/me/addresses/{addressId}` | Required | CUSTOMER | Implemented |
| Customer Management | PUT | `/api/v1/customers/me/addresses/{addressId}` | Required | CUSTOMER | Implemented |
| Customer Management | PATCH | `/api/v1/customers/me/addresses/{addressId}/default` | Required | CUSTOMER | Implemented |
| Shopkeeper Management | GET | `/api/v1/shopkeepers/me` | Required | SHOPKEEPER | Implemented |
| Shopkeeper Management | PUT | `/api/v1/shopkeepers/me` | Required | SHOPKEEPER | Implemented |
| Shopkeeper Management | GET | `/api/v1/shopkeepers/me/subscription-plans` | Required | SHOPKEEPER | Implemented |
| Shop Management | GET | `/api/v1/shopkeepers/me/shops` | Required | SHOPKEEPER | Implemented |
| Shop Management | GET | `/api/v1/shopkeepers/me/shops/{shopId}` | Required | SHOPKEEPER | Implemented |
| Shop Management | PUT | `/api/v1/shopkeepers/me/shops/{shopId}` | Required | SHOPKEEPER | Implemented |
| Shop Management | DELETE | `/api/v1/shopkeepers/me/shops/{shopId}/images/{imageType}` | Required | SHOPKEEPER | Implemented |
| Shop Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/images/{imageType}` | Required | SHOPKEEPER | Implemented |
| Shop Management | PATCH | `/api/v1/shopkeepers/me/shops/{shopId}/status` | Required | SHOPKEEPER | Implemented |
| Shop Management | POST | `/api/v1/shops` | Required | SHOPKEEPER | Implemented |
| Shop Management | GET | `/api/v1/shops/nearby` | No | Public | Implemented |
| Shop Management | GET | `/api/v1/shops/{shopId}` | No | Public | Implemented |
| Shop Categories | GET | `/api/v1/shop-categories` | No | Public | Implemented |
| Product Management | GET | `/api/v1/product-categories` | No | Public | Implemented |
| Product Management | GET | `/api/v1/product-categories/{categoryId}` | No | Public | Implemented |
| Product Management | GET | `/api/v1/products/nearby` | No | Public | Implemented |
| Product Management | GET | `/api/v1/shopkeepers/me/shops/{shopId}/products` | Required | SHOPKEEPER | Implemented |
| Product Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/products` | Required | SHOPKEEPER | Implemented |
| Product Management | DELETE | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}` | Required | SHOPKEEPER | Implemented |
| Product Management | GET | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}` | Required | SHOPKEEPER | Implemented |
| Product Management | PUT | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}` | Required | SHOPKEEPER | Implemented |
| Product Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/images` | Required | SHOPKEEPER | Implemented |
| Product Management | DELETE | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/images/{imageId}` | Required | SHOPKEEPER | Implemented |
| Product Management | PATCH | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/status` | Required | SHOPKEEPER | Implemented |
| Product Management | GET | `/api/v1/shops/{shopId}/products` | No | Public | Implemented |
| Product Management | GET | `/api/v1/shops/{shopId}/products/{productId}` | No | Public | Implemented |
| Inventory Management | GET | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/inventory-transactions` | Required | SHOPKEEPER | Implemented |
| Inventory Management | PATCH | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/minimum-stock-level` | Required | SHOPKEEPER | Implemented |
| Inventory Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/stock/add` | Required | SHOPKEEPER | Implemented |
| Inventory Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/stock/adjust` | Required | SHOPKEEPER | Implemented |
| Inventory Management | POST | `/api/v1/shopkeepers/me/shops/{shopId}/products/{productId}/stock/reduce` | Required | SHOPKEEPER | Implemented |
| Cart Management | DELETE | `/api/v1/customer/me/cart` | Required | CUSTOMER | Implemented |
| Cart Management | GET | `/api/v1/customer/me/cart` | Required | CUSTOMER | Implemented |
| Cart Management | POST | `/api/v1/customer/me/cart/items` | Required | CUSTOMER | Implemented |
| Cart Management | DELETE | `/api/v1/customer/me/cart/items/{itemId}` | Required | CUSTOMER | Implemented |
| Cart Management | PUT | `/api/v1/customer/me/cart/items/{itemId}` | Required | CUSTOMER | Implemented |
| Order Management | GET | `/api/v1/admin/orders` | Required | ADMIN | Implemented |
| Order Management | GET | `/api/v1/admin/orders.csv` | Required | ADMIN | Implemented |
| Order Management | GET | `/api/v1/admin/orders/{orderId}` | Required | ADMIN | Implemented |
| Order Management | GET | `/api/v1/customer/me/orders` | Required | CUSTOMER | Implemented |
| Order Management | POST | `/api/v1/customer/me/orders` | Required | CUSTOMER | Implemented |
| Order Management | GET | `/api/v1/customer/me/orders/{orderId}` | Required | CUSTOMER | Implemented |
| Order Management | POST | `/api/v1/customer/me/orders/{orderId}/cancel` | Required | CUSTOMER | Implemented |
| Order Management | GET | `/api/v1/customer/me/orders/{orderId}/status-history` | Required | CUSTOMER | Implemented |
| Order Management | GET | `/api/v1/shopkeepers/me/orders` | Required | SHOPKEEPER | Implemented |
| Order Management | GET | `/api/v1/shopkeepers/me/orders/accepted` | Required | SHOPKEEPER | Implemented |
| Order Management | GET | `/api/v1/shopkeepers/me/orders/{orderId}` | Required | SHOPKEEPER | Implemented |
| Order Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/accept` | Required | SHOPKEEPER | Implemented |
| Order Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/cod-payment/collected` | Required | SHOPKEEPER | Implemented |
| Order Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/preparing` | Required | SHOPKEEPER | Implemented |
| Order Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/ready` | Required | SHOPKEEPER | Implemented |
| Order Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/reject` | Required | SHOPKEEPER | Implemented |
| Order Management | GET | `/api/v1/shopkeepers/me/orders/{orderId}/status-history` | Required | SHOPKEEPER | Implemented |
| Payment Management | GET | `/api/v1/admin/payments` | Required | ADMIN | Implemented |
| Payment Management | POST | `/api/v1/admin/payments/{paymentId}/reconcile` | Required | ADMIN | Implemented |
| Payment Management | POST | `/api/v1/admin/payments/{paymentId}/refunds` | Required | ADMIN | Implemented |
| Payment Management | POST | `/api/v1/admin/shopkeepers/{shopkeeperId}/cashfree-vendor` | Required | ADMIN | Implemented |
| Payment Management | GET | `/api/v1/customer/me/orders/{orderId}/payment` | Required | CUSTOMER | Implemented |
| Payment Management | POST | `/api/v1/customer/me/orders/{orderId}/payment/session` | Required | CUSTOMER | Implemented |
| Payment Management | POST | `/api/v1/payments/webhooks/cashfree` | No (signed webhook) | Public (Cashfree signature required) | Implemented |
| Delivery Management | GET | `/api/v1/customer/me/orders/{orderId}/tracking` | Required | CUSTOMER | Implemented |
| Delivery Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/delivered` | Required | SHOPKEEPER | Implemented |
| Delivery Management | PATCH | `/api/v1/shopkeepers/me/orders/{orderId}/delivery-assignment` | Required | SHOPKEEPER | Implemented |
| Delivery Management | GET | `/api/v1/shopkeepers/me/orders/{orderId}/delivery-history` | Required | SHOPKEEPER | Implemented |
| Delivery Management | POST | `/api/v1/shopkeepers/me/orders/{orderId}/out-for-delivery` | Required | SHOPKEEPER | Implemented |
| Subscription Management | POST | `/api/v1/admin/subscription-plans` | Required | ADMIN | Implemented |
| Subscription Management | PUT | `/api/v1/admin/subscription-plans/{planId}` | Required | ADMIN | Implemented |
| Subscription Management | PATCH | `/api/v1/admin/subscription-plans/{planId}/status` | Required | ADMIN | Implemented |
| Subscription Management | GET | `/api/v1/admin/subscriptions` | Required | ADMIN | Implemented |
| Subscription Management | GET | `/api/v1/shopkeepers/me/subscriptions` | Required | SHOPKEEPER | Implemented |
| Subscription Management | POST | `/api/v1/shopkeepers/me/subscriptions` | Required | SHOPKEEPER | Implemented |
| Subscription Management | GET | `/api/v1/shopkeepers/me/subscriptions/current` | Required | SHOPKEEPER | Implemented |
| Subscription Management | GET | `/api/v1/shopkeepers/me/subscriptions/{subscriptionId}/history` | Required | SHOPKEEPER | Implemented |
| Admin Management | GET | `/api/v1/admin/audit-logs` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/commissions` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/coupons` | Required | ADMIN | Implemented |
| Admin Management | POST | `/api/v1/admin/coupons` | Required | ADMIN | Implemented |
| Admin Management | PUT | `/api/v1/admin/coupons/{couponId}` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/coupons/{couponId}/status` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/customers` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/dashboard` | Required | ADMIN | Implemented |
| Admin Management | POST | `/api/v1/admin/product-categories` | Required | ADMIN | Implemented |
| Admin Management | PUT | `/api/v1/admin/product-categories/{categoryId}` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/product-categories/{categoryId}/status` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/refunds` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/settlements` | Required | ADMIN | Implemented |
| Admin Management | POST | `/api/v1/admin/shop-categories` | Required | ADMIN | Implemented |
| Admin Management | DELETE | `/api/v1/admin/shop-categories/{categoryId}` | Required | ADMIN | Implemented |
| Admin Management | PUT | `/api/v1/admin/shop-categories/{categoryId}` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/shopkeepers` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/shops` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/shops/pending` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/shops/{shopId}` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/shops/{shopId}/approve` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/shops/{shopId}/performance` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/shops/{shopId}/reactivate` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/shops/{shopId}/reject` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/shops/{shopId}/suspend` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/subscription-payments` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/users/{userId}` | Required | ADMIN | Implemented |
| Admin Management | GET | `/api/v1/admin/users/{userId}/activity` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/users/{userId}/reactivate` | Required | ADMIN | Implemented |
| Admin Management | PATCH | `/api/v1/admin/users/{userId}/suspend` | Required | ADMIN | Implemented |

## Counts

- GET 53; POST 38; PUT 11; PATCH 14; DELETE 7.
- Public (no bearer): 18; role-restricted CUSTOMER: 21; SHOPKEEPER: 40; ADMIN: 41; authenticated without a route role: -15; authenticated total: 105.

Route list is taken from class and method controller mappings. Authentication/role labels reflect security matchers and method-level authorization; ownership checks are enforced by services for tenant-scoped resources.
