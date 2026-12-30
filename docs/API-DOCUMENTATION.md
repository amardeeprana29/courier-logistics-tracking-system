# API Documentation — Courier and Logistics Tracking System

Complete source-based REST API reference for the Java 25 / Spring Boot backend.

- **82 application API operations** (HTTP method + route), including the conditional Spring AI operation.
- **Source snapshot:** Git commit `3fbecda363552cd42a890fda3fe0edea539f54a9`.
- All 82 controller mappings were reconciled against the Spring Security route allowlist. This is a static source reference, not a new live regression test.
- See [README](../README.md), [Security](../SECURITY.md), [Administrator setup](ADMIN_ACCOUNT_SETUP.md), [Setup guide](SETUP-GUIDE.md), and [Architecture](ARCHITECTURE.md) for system setup and operation.

## 1. Base URLs and tools

| Environment | Base URL |
|---|---|
| Native local Spring Boot | `http://localhost:8080` |
| Local Docker Compose | `http://localhost:8081` |
| Hosted Railway demonstration | `https://courier-logistics-tracking-system-production.up.railway.app` |

Append the exact endpoint path below to the base URL. Local defaults may be overridden by configuration. The hosted demonstration may be sleeping, cold-starting, or unavailable; the address is from project documentation, not a newly checked uptime guarantee.

| Tool | Path |
|---|---|
| Health (public) | `/actuator/health` |
| Actuator info (ADMIN) | `/actuator/info` |
| Swagger UI (when enabled) | `/swagger-ui/index.html` |
| JSON OpenAPI (when enabled) | `/v3/api-docs` |
| YAML OpenAPI (when enabled) | `/v3/api-docs.yaml` |

These infrastructure/documentation routes are not counted in the 82 application operations. Swagger describes and exercises REST endpoints but does not bypass authorization. In the hosted configuration AI is disabled and payment simulation is disabled. There are 81 application mappings when the conditional AI controller is disabled; the payment process route still exists but simulation is forbidden unless explicitly enabled. Do not share an administrator JWT or password with recruiters.

## 2. Authentication and authorization

| Access label | Meaning |
|---|---|
| PUBLIC | No JWT required; login and public tracking. |
| AUTH | Active authenticated account; explicitly includes the password-change-required flow for identity, password change and logout. |
| ADMIN | Administrator only, with normal business access requirements. |
| STAFF | ADMIN or OPERATIONS_MANAGER. |
| OWN-C | CUSTOMER, only the profile or shipment/payment owned by that authenticated account. |
| OWN-A | DELIVERY_AGENT, only their linked profile or applicable assigned shipment. |
| BUSINESS | ADMIN, OPERATIONS_MANAGER, CUSTOMER or DELIVERY_AGENT; subject to object-level ownership, assignment and response redaction. |

For protected APIs, send `Authorization: Bearer {{accessToken}}`. For JSON bodies send `Content-Type: application/json`; GET endpoints use no body. IDs are numeric, contact numbers/pincodes are strings, and dates use ISO `YYYY-MM-DD`. Encode URL path/query values when necessary.

1. Prepare a local administrator following the [administrator setup](ADMIN_ACCOUNT_SETUP.md).
2. POST `/api/auth/login` with account email and password. Copy `data.accessToken` into a private Postman environment or Swagger authorization dialog.
3. Inspect GET `/api/auth/me`. If `passwordChangeRequired` is true, PATCH `/api/auth/change-password` before attempting business operations. Then log in again.
4. Use the token for its own role; create linked customer/agent accounts through the administrator account API.
5. JWTs expire after the configured lifetime (900 seconds by project default). No refresh-token endpoint exists. Log in again when needed.
6. POST `/api/auth/logout` and clear the token. Logout/password change/reset/deactivation invalidate applicable previous tokens through account token-version checks.

Business operations require active accounts with no mandatory password change pending. Role rejection is typically 403; object-level ownership checks can deliberately return 404 rather than disclose existence. Application-side access policy and DTO filtering still apply after the URL-level role check.

Never commit passwords, tokens, database credentials or populated secret Postman environments.

## 3. Response conventions

Successful responses are `ResponseStructure<T>`, with HTTP status mirrored in `statusCode`. A response example (illustrative synthetic data):


```json
{
  "statusCode": 200,
  "message": "Customer fetched successfully",
  "data": {
    "id": 1,
    "name": "Demo Customer",
    "email": "customer.demo@example.com",
    "contact": "9000000001",
    "address": "Synthetic Bengaluru address"
  }
}
```

Create operations listed as 201 in the endpoint tables return Created; other successful operations normally return 200, including logical deletion and simulated failed payments. `List` contains an array. `Page` contains paginated content and page metadata; do not depend on unspecified Spring page serialization details without checking the running API/OpenAPI.

Example validation error (message text and timestamp are illustrative):


```json
{
  "timestamp": "2026-12-30T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "errors": {
    "contact": "Contact must contain exactly 10 digits"
  }
}
```

| Status | Typical reason |
|---|---|
| 200 | Successful read/update/action; a simulated payment may have data.paymentStatus FAILED. |
| 201 | Successful creation. |
| 400 | Invalid DTO, JSON, enum, type, required parameter, field, password confirmation or invalid input. |
| 401 | Missing/invalid/expired/revoked credentials, or failed authentication. |
| 403 | Role or policy prohibition, e.g. mandatory password change, simulation disabled, forbidden self-service fields. |
| 404 | Missing resource or deliberately hidden unauthorized object; some collection lookups return 404 for an empty result. |
| 409 | Duplicate identity, invalid lifecycle transition, capacity/assignment conflict, or account/payment state conflict. |
| 429 | Login/public tracking/AI rate protection, as applicable. |
| 503 | Temporary lock contention, AI inference busy, or AI service unavailable. |
| 405 / 415 | Unsupported HTTP method/media type when the request reaches MVC; security may reject unallowlisted routes earlier. |
| 500 | Unexpected server error. |

The public tracking controller uses the normal `statusCode/message/data` envelope even for its explicit error returns; `data` is null. Security/filter errors and general exception-handler errors can have the alternate `status/error/message/timestamp` shape. Always check the actual HTTP status before reading `data`.

## 4. Endpoint inventory

**Reading the reference:** Every row specifies a real controller mapping. `{name}` in a route denotes a required path parameter. Query defaults shown beside the parameter are optional; parameters marked required must be supplied. JSON links jump to reusable body examples and validation rules. Status column shows success, not every possible error. Inputs that pass DTO validation may still fail business/authorization checks.

| Module | Endpoints |
|---|---:|
| Authentication | 4 |
| Account management | 6 |
| Customer | 9 |
| Delivery agent | 13 |
| Warehouse | 14 |
| Shipment | 18 |
| Package | 5 |
| Payment | 6 |
| Tracking history | 5 |
| Public tracking | 1 |
| Spring AI assistant | 1 |
| **Total** | **82** |

### 4.1 Authentication (4 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 1 | **POST** `/api/auth/login` | PUBLIC | JSON: [`LoginRequest`](#loginrequest) | 200; [`LoginResponse`](#loginresponse) | Authenticates credentials and returns a Bearer JWT and user metadata; rate-limited. |
| 2 | **GET** `/api/auth/me` | AUTH | — | 200; [`AuthenticatedUserResponse`](#authenticateduserresponse) | Returns identity and role of the current authenticated principal. |
| 3 | **PATCH** `/api/auth/change-password` | AUTH | JSON: [`ChangePasswordRequest`](#changepasswordrequest) | 200; String | Validates current password and confirmation, applies policy and revokes prior tokens; log in again. |
| 4 | **POST** `/api/auth/logout` | AUTH | — | 200; String | Revokes existing tokens for the current account; clear the client token. |

### 4.2 Account management (6 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 5 | **POST** `/api/accounts` | ADMIN | JSON: [`AccountCreateRequest`](#accountcreaterequest) | 201; [`AccountResponse`](#accountresponse) | Creates an active role-linked account with mandatory initial password change. |
| 6 | **GET** `/api/accounts` | ADMIN | `pageNumber` (int; default `0`); `pageSize` (int; default `10`); `sortBy` (String; default `id`); `direction` (String; default `asc`) | 200; Page of [`AccountResponse`](#accountresponse) | Returns paginated account metadata; password hashes are never returned. |
| 7 | **GET** `/api/accounts/{id}` | ADMIN | — | 200; [`AccountResponse`](#accountresponse) | Returns account metadata by account ID. |
| 8 | **PATCH** `/api/accounts/{id}/activate` | ADMIN | — | 200; [`AccountResponse`](#accountresponse) | Reactivates a valid existing account; an already-active account conflicts. |
| 9 | **PATCH** `/api/accounts/{id}/deactivate` | ADMIN | — | 200; [`AccountResponse`](#accountresponse) | Deactivates an account and revokes tokens; cannot deactivate self or the last active administrator. |
| 10 | **PATCH** `/api/accounts/{id}/reset-password` | ADMIN | JSON: [`AccountPasswordResetRequest`](#accountpasswordresetrequest) | 200; [`AccountResponse`](#accountresponse) | Administrator resets another account password, requires change at next login, and revokes old tokens. |

### 4.3 Customer (9 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 11 | **POST** `/api/customers` | STAFF | JSON: [`CustomerRequest`](#customerrequest) | 201; [`CustomerResponse`](#customerresponse) | Creates a customer; email and contact must be unique. |
| 12 | **GET** `/api/customers` | STAFF | — | 200; List of [`CustomerResponse`](#customerresponse) | Lists customers; empty result returns 404. |
| 13 | **GET** `/api/customers/{id}` | STAFF / OWN-C | — | 200; [`CustomerResponse`](#customerresponse) | Staff can read any permitted record; customer can read own profile only. |
| 14 | **GET** `/api/customers/email/{email}` | STAFF | — | 200; [`CustomerResponse`](#customerresponse) | Looks up a customer by email. |
| 15 | **GET** `/api/customers/contact/{contact}` | STAFF | — | 200; [`CustomerResponse`](#customerresponse) | Looks up a customer by ten-digit contact. |
| 16 | **GET** `/api/customers/pagination/{pageNumber}/{pageSize}/{fieldName}` | STAFF | — | 200; Page of [`CustomerResponse`](#customerresponse) | Zero-based page, ascending field sort; empty result returns 404. |
| 17 | **PATCH** `/api/customers/{id}` | STAFF / OWN-C | JSON: [`CustomerUpdateRequest`](#customerupdaterequest) | 200; [`CustomerResponse`](#customerresponse) | Partial update; customer self-service cannot change email. |
| 18 | **PUT** `/api/customers/{id}` | STAFF | JSON: [`CustomerRequest`](#customerrequest) | 200; [`CustomerResponse`](#customerresponse) | Full replacement of customer profile; duplicate email/contact conflicts. |
| 19 | **DELETE** `/api/customers/{id}` | STAFF | — | 200; String | Soft-deactivates customer; ongoing shipments block deactivation. |

### 4.4 Delivery agent (13 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 20 | **POST** `/api/delivery-agents` | STAFF | JSON: [`DeliveryAgentRequest`](#deliveryagentrequest) | 201; [`DeliveryAgentResponse`](#deliveryagentresponse) | Creates agent with unavailable status, zero rating and active flag; unique identity fields. |
| 21 | **GET** `/api/delivery-agents` | STAFF | — | 200; List of [`DeliveryAgentResponse`](#deliveryagentresponse) | Lists agents; empty list can return 200. |
| 22 | **GET** `/api/delivery-agents/{id}` | STAFF / OWN-A | — | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Staff or the linked agent's own profile only. |
| 23 | **GET** `/api/delivery-agents/email/{email}` | STAFF | — | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Looks up agent by email. |
| 24 | **GET** `/api/delivery-agents/contact/{contact}` | STAFF | — | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Looks up agent by contact. |
| 25 | **GET** `/api/delivery-agents/vehicle/{vehicleNumber}` | STAFF | — | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Looks up agent by vehicle number. |
| 26 | **GET** `/api/delivery-agents/rating/greater-than/{rating}` | STAFF | — | 200; List of [`DeliveryAgentResponse`](#deliveryagentresponse) | Filters by rating strictly greater than threshold; range 0–5. |
| 27 | **GET** `/api/delivery-agents/sort-by-rating` | STAFF | `direction` (String; default `desc`) | 200; List of [`DeliveryAgentResponse`](#deliveryagentresponse) | Orders by rating in requested ascending/descending direction. |
| 28 | **PUT** `/api/delivery-agents/{id}` | STAFF | JSON: [`DeliveryAgentRequest`](#deliveryagentrequest) | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Full replacement of agent profile; uniqueness rules apply. |
| 29 | **PATCH** `/api/delivery-agents/{id}` | STAFF / OWN-A | JSON: [`DeliveryAgentUpdateRequest`](#deliveryagentupdaterequest) | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Partial update; self-service permits name/contact only. |
| 30 | **PATCH** `/api/delivery-agents/{id}/availability` | STAFF / OWN-A | JSON: [`DeliveryAgentAvailabilityRequest`](#deliveryagentavailabilityrequest) | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Availability update; cannot make agent available while handling an ongoing shipment. |
| 31 | **PATCH** `/api/delivery-agents/{id}/rating` | STAFF | JSON: [`DeliveryAgentRatingRequest`](#deliveryagentratingrequest) | 200; [`DeliveryAgentResponse`](#deliveryagentresponse) | Staff sets rating between 0 and 5. |
| 32 | **DELETE** `/api/delivery-agents/{id}` | STAFF | — | 200; String | Soft-deactivation; active shipment assignment blocks deactivation. |

### 4.5 Warehouse (14 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 33 | **POST** `/api/warehouses` | STAFF | JSON: [`WarehouseRequest`](#warehouserequest) | 201; [`WarehouseResponse`](#warehouseresponse) | Creates active OPEN warehouse with zero occupancy; unique code/contact and optional email. |
| 34 | **GET** `/api/warehouses` | STAFF | — | 200; List of [`WarehouseResponse`](#warehouseresponse) | Lists warehouses; may be empty. |
| 35 | **GET** `/api/warehouses/{id}` | STAFF | — | 200; [`WarehouseResponse`](#warehouseresponse) | Fetches warehouse by ID. |
| 36 | **GET** `/api/warehouses/code/{warehouseCode}` | STAFF | — | 200; [`WarehouseResponse`](#warehouseresponse) | Finds warehouse by unique code. |
| 37 | **GET** `/api/warehouses/city/{city}` | STAFF | — | 200; List of [`WarehouseResponse`](#warehouseresponse) | Filters by city. |
| 38 | **GET** `/api/warehouses/status/{status}` | STAFF | — | 200; List of [`WarehouseResponse`](#warehouseresponse) | Filters by operational status. |
| 39 | **GET** `/api/warehouses/active` | STAFF | — | 200; List of [`WarehouseResponse`](#warehouseresponse) | Lists active warehouses. |
| 40 | **GET** `/api/warehouses/available-capacity` | STAFF | `requiredPackages` (Integer; required); `requiredWeight` (BigDecimal; required) | 200; List of [`WarehouseResponse`](#warehouseresponse) | Finds active OPEN warehouses with sufficient remaining package and weight capacity. |
| 41 | **GET** `/api/warehouses/pagination` | STAFF | `page` (int; default `0`); `size` (int; default `5`); `sortBy` (String; default `id`); `sortDirection` (String; default `ASC`) | 200; Page of [`WarehouseResponse`](#warehouseresponse) | Returns sorted, paginated warehouses; size no greater than 100. |
| 42 | **PUT** `/api/warehouses/{id}` | STAFF | JSON: [`WarehouseRequest`](#warehouserequest) | 200; [`WarehouseResponse`](#warehouseresponse) | Full replacement of warehouse profile and capacity, subject to occupancy checks. |
| 43 | **PATCH** `/api/warehouses/{id}` | STAFF | JSON: [`WarehousePatchRequest`](#warehousepatchrequest) | 200; [`WarehouseResponse`](#warehouseresponse) | Partial update of editable fields; requires at least one field. |
| 44 | **PATCH** `/api/warehouses/{id}/status` | STAFF | JSON: [`WarehouseStatusUpdateRequest`](#warehousestatusupdaterequest) | 200; [`WarehouseResponse`](#warehouseresponse) | Changes OPEN/CLOSED/MAINTENANCE status; inventory restrictions apply. |
| 45 | **PATCH** `/api/warehouses/{id}/capacity` | STAFF | JSON: [`WarehouseCapacityUpdateRequest`](#warehousecapacityupdaterequest) | 200; [`WarehouseResponse`](#warehouseresponse) | Changes package and/or weight capacity; cannot go below current inventory. |
| 46 | **DELETE** `/api/warehouses/{id}` | STAFF | — | 200; [`WarehouseResponse`](#warehouseresponse) | Soft-deactivation; linked shipments or remaining inventory block deletion. |

### 4.6 Shipment (18 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 47 | **POST** `/api/shipments` | STAFF | JSON: [`ShipmentRequest`](#shipmentrequest) | 201; [`ShipmentResponse`](#shipmentresponse) | Books shipment, package, pending payment and initial history in one transaction. |
| 48 | **GET** `/api/shipments` | STAFF | — | 200; List of [`ShipmentResponse`](#shipmentresponse) | Lists shipments for staff. |
| 49 | **GET** `/api/shipments/{id}` | BUSINESS | — | 200; [`ShipmentResponse`](#shipmentresponse) | Authorized shipment read by ID with role-specific response filtering. |
| 50 | **GET** `/api/shipments/tracking/{trackingNo}` | BUSINESS | — | 200; [`ShipmentResponse`](#shipmentresponse) | Authorized shipment read by tracking number; not the public tracking projection. |
| 51 | **GET** `/api/shipments/customer/{customerId}` | STAFF / OWN-C | — | 200; List of [`ShipmentResponse`](#shipmentresponse) | Staff or own customer; nonexistent parent or inaccessible shipment is not exposed. |
| 52 | **GET** `/api/shipments/warehouse/{warehouseId}` | STAFF | — | 200; List of [`ShipmentResponse`](#shipmentresponse) | Lists shipments associated with warehouse; parent must exist. |
| 53 | **GET** `/api/shipments/agent/{agentId}` | STAFF / OWN-A | — | 200; List of [`ShipmentResponse`](#shipmentresponse) | Staff or linked agent; returns applicable role-filtered shipment views. |
| 54 | **GET** `/api/shipments/route` | STAFF | `source` (String; required); `destination` (String; required) | 200; List of [`ShipmentResponse`](#shipmentresponse) | Filters by source and destination. |
| 55 | **GET** `/api/shipments/delivery-date` | STAFF | `deliveryDate` (LocalDate; required) | 200; List of [`ShipmentResponse`](#shipmentresponse) | Filters by expected delivery date (ISO date). |
| 56 | **GET** `/api/shipments/status/{status}` | STAFF | — | 200; List of [`ShipmentResponse`](#shipmentresponse) | Filters by shipment status. |
| 57 | **GET** `/api/shipments/pagination` | STAFF | `page` (int; default `0`); `size` (int; default `5`); `sortBy` (String; default `id`); `sortDirection` (String; default `ASC`) | 200; Page of [`ShipmentResponse`](#shipmentresponse) | Paged and sorted shipment list; size no greater than 100. |
| 58 | **PATCH** `/api/shipments/{id}/status` | STAFF / OWN-A | JSON: [`ShipmentStatusUpdateRequest`](#shipmentstatusupdaterequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Enforces state transitions, assignment, payment and occupancy constraints; history is recorded. |
| 59 | **PATCH** `/api/shipments/{id}/agent` | STAFF | JSON: [`ShipmentAgentUpdateRequest`](#shipmentagentupdaterequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Reassigns nonterminal shipment to a different eligible available agent. |
| 60 | **PATCH** `/api/shipments/{id}/warehouse` | STAFF | JSON: [`ShipmentWarehouseUpdateRequest`](#shipmentwarehouseupdaterequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Reassigns warehouse before warehouse entry; validates capacity and operational status. |
| 61 | **PATCH** `/api/shipments/{id}/destination` | STAFF | JSON: [`ShipmentDestinationUpdateRequest`](#shipmentdestinationupdaterequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Updates destination/receiver details through IN_WAREHOUSE; location and remarks required. |
| 62 | **PATCH** `/api/shipments/{id}/details` | STAFF | JSON: [`ShipmentDetailsUpdateRequest`](#shipmentdetailsupdaterequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Updates eligible package/weight or administrative details; recalculates eligible payment amount. |
| 63 | **PATCH** `/api/shipments/{id}/cancel` | STAFF / OWN-C | JSON: [`ShipmentCancellationRequest`](#shipmentcancellationrequest) | 200; [`ShipmentResponse`](#shipmentresponse) | Cancels order only before pickup; staff or owning customer. |
| 64 | **DELETE** `/api/shipments/{id}` | STAFF | `reason` (String; required); `location` (String; required) | 200; [`ShipmentResponse`](#shipmentresponse) | Logical cancellation, not physical deletion; reason and location are required query parameters. |

### 4.7 Package (5 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 65 | **GET** `/api/packages` | STAFF | — | 200; List of [`PackageResponse`](#packageresponse) | Lists packages; empty result returns 404. |
| 66 | **GET** `/api/packages/{id}` | BUSINESS | — | 200; [`PackageResponse`](#packageresponse) | Authorized package lookup through linked shipment. |
| 67 | **GET** `/api/packages/shipment/{shipmentId}` | BUSINESS | — | 200; [`PackageResponse`](#packageresponse) | Authorized package lookup by shipment ID. |
| 68 | **GET** `/api/packages/type/{packageType}` | STAFF | — | 200; List of [`PackageResponse`](#packageresponse) | Filters package category; empty result returns 404. |
| 69 | **GET** `/api/packages/fragile/{fragile}` | STAFF | — | 200; List of [`PackageResponse`](#packageresponse) | Filters by fragile flag; empty result returns 404. |

### 4.8 Payment (6 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 70 | **GET** `/api/payments` | STAFF | — | 200; List of [`PaymentResponse`](#paymentresponse) | Lists payments; empty result returns 404. |
| 71 | **GET** `/api/payments/{id}` | STAFF / OWN-C | — | 200; [`PaymentResponse`](#paymentresponse) | Staff or owning customer through linked shipment. |
| 72 | **GET** `/api/payments/shipment/{shipmentId}` | STAFF / OWN-C | — | 200; [`PaymentResponse`](#paymentresponse) | Staff or owning customer by shipment ID. |
| 73 | **GET** `/api/payments/status/{paymentStatus}` | STAFF | — | 200; List of [`PaymentResponse`](#paymentresponse) | Filters by payment status; empty result returns 404. |
| 74 | **GET** `/api/payments/page` | STAFF | `page` (int; default `0`); `size` (int; default `10`); `sortBy` (String; default `id`); `direction` (String; default `asc`) | 200; Page of [`PaymentResponse`](#paymentresponse) | Paginated payment list; size no greater than 100. |
| 75 | **PATCH** `/api/payments/{id}/process` | STAFF / OWN-C | JSON: [`PaymentProcessRequest`](#paymentprocessrequest) | 200; [`PaymentResponse`](#paymentresponse) | Simulates successful/failed eligible noncash payment; feature flag required; no real money. |

### 4.9 Tracking history (5 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 76 | **GET** `/api/tracking-history` | STAFF | — | 200; List of [`TrackingHistoryResponse`](#trackinghistoryresponse) | Lists tracking events; empty result returns 404. |
| 77 | **GET** `/api/tracking-history/{id}` | BUSINESS | — | 200; [`TrackingHistoryResponse`](#trackinghistoryresponse) | Authorized tracking event read through shipment relationship. |
| 78 | **GET** `/api/tracking-history/shipment/{shipmentId}` | BUSINESS | — | 200; List of [`TrackingHistoryResponse`](#trackinghistoryresponse) | Authorized tracking history for shipment ID. |
| 79 | **GET** `/api/tracking-history/tracking-number/{trackingNo}` | BUSINESS | — | 200; List of [`TrackingHistoryResponse`](#trackinghistoryresponse) | Authorized tracking history by shipment tracking number. |
| 80 | **GET** `/api/tracking-history/page` | STAFF | `page` (int; default `0`); `size` (int; default `10`); `sortBy` (String; default `eventTimestamp`); `direction` (String; default `desc`) | 200; Page of [`TrackingHistoryResponse`](#trackinghistoryresponse) | Paged history, default newest event time first; size no greater than 100. |

### 4.10 Public tracking (1 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 81 | **GET** `/api/public/tracking/{trackingNo}` | PUBLIC | — | 200; [`PublicTrackingResponse`](#publictrackingresponse) | Public privacy-safe status, estimated delivery date and milestones; rate-limited; no names, addresses, payments or locations. |

### 4.11 Spring AI assistant (1 operations)
| # | Method and route | Access | Request | Success / data | Behavior |
|---:|---|---|---|---|---|
| 82 | **POST** `/api/ai/assistant` | BUSINESS | JSON: [`AiAssistantRequest`](#aiassistantrequest) | 200; [`AiAssistantResponse`](#aiassistantresponse) | Optional Ollama-backed authorized read-only shipment assistant; rate and concurrency limited; unavailable when AI disabled. |

## 5. Practical URL examples

Use the base URL for your environment and the authorization indicated in the inventory. Replace illustrative IDs and tracking numbers with values returned by your own synthetic setup, and supply actual dates when testing.

| Operation | Example request target |
|---|---|
| Customer email | `GET /api/customers/email/customer.demo%40example.com` |
| Customer contact | `GET /api/customers/contact/9000000001` |
| Customer pagination | `GET /api/customers/pagination/0/10/id` |
| Agent vehicle | `GET /api/delivery-agents/vehicle/KA01DE1234` |
| Agent rating threshold | `GET /api/delivery-agents/rating/greater-than/4.0` |
| Agent rating sorting | `GET /api/delivery-agents/sort-by-rating?direction=desc` |
| Warehouse code | `GET /api/warehouses/code/DEMO-BLR-01` |
| Warehouse city | `GET /api/warehouses/city/Bengaluru` |
| Warehouse status | `GET /api/warehouses/status/OPEN` |
| Warehouse capacity | `GET /api/warehouses/available-capacity?requiredPackages=2&requiredWeight=3.50` |
| Warehouse page | `GET /api/warehouses/pagination?page=0&size=5&sortBy=id&sortDirection=ASC` |
| Shipment by ID | `GET /api/shipments/1` |
| Shipment tracking | `GET /api/shipments/tracking/{{trackingNo}}` |
| Shipment by customer | `GET /api/shipments/customer/1` |
| Shipment by agent | `GET /api/shipments/agent/1` |
| Shipment by warehouse | `GET /api/shipments/warehouse/1` |
| Shipment route | `GET /api/shipments/route?source=Bengaluru&destination=Pune` |
| Delivery date | `GET /api/shipments/delivery-date?deliveryDate=2027-01-05` |
| Shipment status | `GET /api/shipments/status/ORDER_PLACED` |
| Shipment pagination | `GET /api/shipments/pagination?page=0&size=5&sortBy=createdAt&sortDirection=DESC` |
| Shipment logical deletion | `DELETE /api/shipments/1?reason=Demo%20cancellation&location=Bengaluru` |
| Package by shipment | `GET /api/packages/shipment/1` |
| Package type | `GET /api/packages/type/ELECTRONICS` |
| Fragility | `GET /api/packages/fragile/true` |
| Payment status | `GET /api/payments/status/PENDING` |
| Payment page | `GET /api/payments/page?page=0&size=10&sortBy=id&direction=asc` |
| Tracking history | `GET /api/tracking-history/tracking-number/{{trackingNo}}` |
| Tracking history page | `GET /api/tracking-history/page?page=0&size=10&sortBy=eventTimestamp&direction=desc` |
| Account page | `GET /api/accounts?pageNumber=0&pageSize=10&sortBy=id&direction=asc` |
| Public tracking | `GET /api/public/tracking/{{trackingNo}}` |

**Pagination:** all page indexes start at 0. The account, warehouse, shipment, payment and tracking-history APIs cap size at 100; customer pagination uses path parameters and its own implementation. Use a valid mapped field and positive size.

| API | Accepted sort fields |
|---|---|
| Account | id, email, role, active, createdAt, updatedAt |
| Customer | Use a real mapped Customer property (recommended: id); no explicit whitelist in this implementation. |
| Warehouse | id, warehouseName, warehouseCode, city, state, capacity, capacityWeight, currentOccupancy, currentWeight, operationalStatus, active, createdAt, updatedAt |
| Shipment | id, trackingNo, source, destination, weight, deliveryDate, status, createdAt, updatedAt, pickedUpAt, deliveredAt, cancelledAt |
| Payment | id, amount, paymentMethod, paymentStatus, paidAt, createdAt, updatedAt |
| Tracking history | id, eventTimestamp, location, status, previousStatus, shipmentId, trackingNo |

For a quick public health check in Windows PowerShell:

```powershell
Invoke-RestMethod "http://localhost:8081/actuator/health"
```

## 6. Request schemas and JSON examples

All examples use synthetic data. `{{accountEmail}}`, `{{password}}`, `{{newPassword}}`, `{{temporaryPassword}}`, `{{deliveryDate}}`, and `{{trackingNo}}` are Postman placeholders; resolve them before sending. Password samples are deliberately not literal credentials. Choose today or a future ISO date for new shipments, using the application/database clock. Replace IDs with actual active eligible entities returned by earlier steps.

Field constraints below are extracted from controller-facing DTOs. “Optional” means not marked required by Bean Validation, not that all operations allow an empty body or arbitrary field combinations. Services impose additional cross-field, authorization, uniqueness and lifecycle conditions. Use enum names exactly as shown in section 8.

### AccountCreateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `email` | `String` | required; nonblank; email syntax; max 150 chars |
| `password` | `String` | required; min 15 chars, max 72 chars |
| `confirmPassword` | `String` | required; max 72 chars |
| `role` | `UserRole` | required |
| `customerId` | `Long` | > 0 |
| `deliveryAgentId` | `Long` | > 0 |

```json
{
  "email": "customer.demo@example.com",
  "password": "{{temporaryPassword}}",
  "confirmPassword": "{{temporaryPassword}}",
  "role": "CUSTOMER",
  "customerId": 1,
  "deliveryAgentId": null
}
```

### AccountPasswordResetRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `newPassword` | `String` | required; min 15 chars, max 72 chars |
| `confirmPassword` | `String` | required; max 72 chars |

```json
{
  "newPassword": "{{temporaryPassword}}",
  "confirmPassword": "{{temporaryPassword}}"
}
```

### AiAssistantRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `message` | `String` | required; max 1000 chars |

```json
{
  "message": "What is the status of my shipment {{trackingNo}}?"
}
```

### ChangePasswordRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `currentPassword` | `String` | required; min 1 chars, max 72 chars |
| `newPassword` | `String` | required; min 15 chars, max 72 chars |
| `confirmPassword` | `String` | required; max 72 chars |

```json
{
  "currentPassword": "{{password}}",
  "newPassword": "{{newPassword}}",
  "confirmPassword": "{{newPassword}}"
}
```

### CustomerRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `name` | `String` | required; nonblank; max 100 chars |
| `email` | `String` | required; nonblank; email syntax; max 150 chars |
| `contact` | `String` | required; nonblank; exactly 10 digits |
| `address` | `String` | required; nonblank; max 500 chars |

```json
{
  "name": "Demo Customer",
  "email": "customer.demo@example.com",
  "contact": "9000000001",
  "address": "Synthetic Bengaluru address"
}
```

### CustomerUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `name` | `String` | Optional / service validation applies |
| `email` | `String` | Optional / service validation applies |
| `contact` | `String` | Optional / service validation applies |
| `address` | `String` | Optional / service validation applies |

```json
{
  "address": "Updated synthetic address"
}
```

### DeliveryAgentAvailabilityRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `availabilityStatus` | `Boolean` | required |

```json
{
  "availabilityStatus": true
}
```

### DeliveryAgentRatingRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `rating` | `Double` | required; ≥ 0.0; ≤ 5.0 |

```json
{
  "rating": 4.5
}
```

### DeliveryAgentRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `name` | `String` | required; nonblank; max 100 chars |
| `email` | `String` | required; nonblank; email syntax |
| `contact` | `String` | required; nonblank; exactly 10 digits |
| `vehicleNumber` | `String` | required; nonblank |
| `vehicleType` | `VehicleType` | required |
| `licenseNumber` | `String` | required; nonblank |

```json
{
  "name": "Demo Agent",
  "email": "agent.demo@example.com",
  "contact": "9000000002",
  "vehicleNumber": "KA01DE1234",
  "vehicleType": "BIKE",
  "licenseNumber": "DEMO-LICENSE-01"
}
```

### DeliveryAgentUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `name` | `String` | max 100 chars |
| `email` | `String` | email syntax |
| `contact` | `String` | exactly 10 digits |
| `vehicleNumber` | `String` | Optional / service validation applies |
| `vehicleType` | `VehicleType` | Optional / service validation applies |
| `licenseNumber` | `String` | Optional / service validation applies |

```json
{
  "name": "Demo Agent Updated"
}
```

### LoginRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `email` | `String` | required; nonblank; email syntax; max 150 chars |
| `password` | `String` | required; min 1 chars, max 72 chars |

```json
{
  "email": "{{accountEmail}}",
  "password": "{{password}}"
}
```

### PackageRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `packageType` | `PackageType` | required |
| `packageCount` | `Integer` | required; ≥ 1 |
| `fragile` | `Boolean` | required |
| `length` | `BigDecimal` | required; ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `width` | `BigDecimal` | required; ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `height` | `BigDecimal` | required; ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `description` | `String` | max 500 chars |

```json
{
  "packageType": "ELECTRONICS",
  "packageCount": 1,
  "fragile": true,
  "length": 20,
  "width": 15,
  "height": 10,
  "description": "Synthetic demo parcel"
}
```

### PackageUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `packageType` | `PackageType` | Optional / service validation applies |
| `packageCount` | `Integer` | > 0 |
| `fragile` | `Boolean` | Optional / service validation applies |
| `length` | `BigDecimal` | ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `width` | `BigDecimal` | ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `height` | `BigDecimal` | ≥ 0.01; max 6 integer digits, 2 fraction digits |
| `description` | `String` | max 500 chars |

```json
{
  "packageCount": 2
}
```

### PaymentProcessRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `successful` | `Boolean` | required |

```json
{
  "successful": true
}
```

### ShipmentAgentUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `deliveryAgentId` | `Long` | required; > 0 |
| `location` | `String` | required; nonblank; max 150 chars |
| `remarks` | `String` | required; nonblank; max 500 chars |

```json
{
  "deliveryAgentId": 2,
  "location": "Bengaluru",
  "remarks": "Assigned replacement agent"
}
```

### ShipmentCancellationRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `cancellationReason` | `String` | required; nonblank; max 500 chars |
| `location` | `String` | required; nonblank; max 150 chars |

```json
{
  "cancellationReason": "Synthetic booking cancellation",
  "location": "Bengaluru"
}
```

### ShipmentDestinationUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `destination` | `String` | max 100 chars |
| `receiverName` | `String` | max 100 chars |
| `receiverContact` | `String` | exactly 10 digits |
| `deliveryAddress` | `String` | max 255 chars |
| `deliveryPincode` | `String` | exactly 6 digits |
| `location` | `String` | required; nonblank; max 150 chars |
| `remarks` | `String` | required; nonblank; max 500 chars |

```json
{
  "destination": "Hyderabad",
  "receiverName": "Demo Receiver",
  "deliveryAddress": "Synthetic Hyderabad address",
  "deliveryPincode": "500001",
  "location": "Bengaluru",
  "remarks": "Updated destination"
}
```

### ShipmentDetailsUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `weight` | `BigDecimal` | ≥ 0.01; max 10 integer digits, 2 fraction digits |
| `deliveryDate` | `LocalDate` | Optional / service validation applies |
| `specialInstructions` | `String` | max 500 chars |
| `packageEntity` | `PackageUpdateRequest` | nested validation |
| `location` | `String` | required; nonblank; max 150 chars |
| `remarks` | `String` | required; nonblank; max 500 chars |

```json
{
  "weight": 3.0,
  "packageEntity": {
    "packageCount": 2
  },
  "location": "Bengaluru",
  "remarks": "Corrected parcel details"
}
```

### ShipmentRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `customerId` | `Long` | required; > 0 |
| `deliveryAgentId` | `Long` | required; > 0 |
| `warehouseId` | `Long` | required; > 0 |
| `source` | `String` | required; nonblank; max 100 chars |
| `destination` | `String` | required; nonblank; max 100 chars |
| `weight` | `BigDecimal` | required; ≥ 0.01; max 10 integer digits, 2 fraction digits |
| `senderName` | `String` | required; nonblank; max 100 chars |
| `senderContact` | `String` | required; nonblank; exactly 10 digits |
| `pickupAddress` | `String` | required; nonblank; max 255 chars |
| `pickupPincode` | `String` | required; nonblank; exactly 6 digits |
| `receiverName` | `String` | required; nonblank; max 100 chars |
| `receiverContact` | `String` | required; nonblank; exactly 10 digits |
| `deliveryAddress` | `String` | required; nonblank; max 255 chars |
| `deliveryPincode` | `String` | required; nonblank; exactly 6 digits |
| `deliveryDate` | `LocalDate` | required; today or future |
| `specialInstructions` | `String` | max 500 chars |
| `paymentMethod` | `PaymentMethod` | required |
| `packageEntity` | `PackageRequest` | required; nested validation |

```json
{
  "customerId": 1,
  "deliveryAgentId": 1,
  "warehouseId": 1,
  "source": "Bengaluru",
  "destination": "Pune",
  "weight": 2.5,
  "senderName": "Demo Sender",
  "senderContact": "9000000004",
  "pickupAddress": "Synthetic pickup address",
  "pickupPincode": "560001",
  "receiverName": "Demo Receiver",
  "receiverContact": "9000000005",
  "deliveryAddress": "Synthetic Pune address",
  "deliveryPincode": "411001",
  "deliveryDate": "{{deliveryDate}}",
  "specialInstructions": "Handle carefully",
  "paymentMethod": "CASH",
  "packageEntity": {
    "packageType": "ELECTRONICS",
    "packageCount": 1,
    "fragile": true,
    "length": 20,
    "width": 15,
    "height": 10,
    "description": "Synthetic demo parcel"
  }
}
```

### ShipmentStatusUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `status` | `String` | required; nonblank; max 30 chars |
| `location` | `String` | required; nonblank; max 150 chars |
| `remarks` | `String` | max 500 chars |

```json
{
  "status": "PICKUP_SCHEDULED",
  "location": "Bengaluru",
  "remarks": "Pickup scheduled"
}
```

### ShipmentWarehouseUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `warehouseId` | `Long` | required; > 0 |
| `location` | `String` | required; nonblank; max 150 chars |
| `remarks` | `String` | required; nonblank; max 500 chars |

```json
{
  "warehouseId": 2,
  "location": "Bengaluru",
  "remarks": "Assigned replacement warehouse"
}
```

### WarehouseCapacityUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `capacity` | `Integer` | > 0 |
| `capacityWeight` | `BigDecimal` | ≥ 0.01; max 10 integer digits, 2 fraction digits |

```json
{
  "capacity": 150,
  "capacityWeight": 1000.0
}
```

### WarehousePatchRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `warehouseName` | `String` | max 100 chars |
| `warehouseCode` | `String` | max 30 chars |
| `email` | `String` | email syntax; max 100 chars |
| `contact` | `String` | exactly 10 digits |
| `address` | `String` | max 255 chars |
| `city` | `String` | max 100 chars |
| `state` | `String` | max 100 chars |
| `pincode` | `String` | exactly 6 digits |
| `capacity` | `Integer` | > 0 |
| `capacityWeight` | `BigDecimal` | ≥ 0.01; max 10 integer digits, 2 fraction digits |

```json
{
  "city": "Bengaluru"
}
```

### WarehouseRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `warehouseName` | `String` | required; nonblank; max 100 chars |
| `warehouseCode` | `String` | required; nonblank; max 30 chars |
| `email` | `String` | email syntax; max 100 chars |
| `contact` | `String` | required; nonblank; exactly 10 digits |
| `address` | `String` | required; nonblank; max 255 chars |
| `city` | `String` | required; nonblank; max 100 chars |
| `state` | `String` | required; nonblank; max 100 chars |
| `pincode` | `String` | required; nonblank; exactly 6 digits |
| `capacity` | `Integer` | required; > 0 |
| `capacityWeight` | `BigDecimal` | required; ≥ 0.01; max 10 integer digits, 2 fraction digits |

```json
{
  "warehouseName": "Demo Bengaluru Warehouse",
  "warehouseCode": "DEMO-BLR-01",
  "email": "warehouse.demo@example.com",
  "contact": "9000000003",
  "address": "Synthetic warehouse address",
  "city": "Bengaluru",
  "state": "Karnataka",
  "pincode": "560001",
  "capacity": 100,
  "capacityWeight": 500.0
}
```

### WarehouseStatusUpdateRequest
| Field | Java type | DTO constraints |
|---|---|---|
| `operationalStatus` | `String` | required; nonblank |

```json
{
  "operationalStatus": "OPEN"
}
```

### Request-specific service rules

- **AccountCreateRequest:** ADMIN/OPERATIONS_MANAGER must have neither profile ID; CUSTOMER must link exactly one active customer and no agent; DELIVERY_AGENT must link exactly one active delivery agent and no customer. Each linked profile can have only one account. New account is active and must change its initial password.
- **LoginRequest, ChangePasswordRequest, AccountPasswordResetRequest:** new passwords must contain at least 15 characters and at most 72 UTF-8 bytes, with matching confirmation; they must differ from the existing password. Login/current password lengths are different from new-password policy. Resetting your own account via administrator reset is not allowed; use change-password.
- **CustomerUpdateRequest:** staff can update supplied editable fields, including email; owner can change only name, contact and address; the owner needs at least one permitted field. Service validates nonblank values, formats and uniqueness.
- **DeliveryAgentUpdateRequest:** staff can update profile fields; owner may change name/contact only and must provide at least one permitted field. Agent email, vehicle number/type and license number are staff-controlled.
- **WarehousePatchRequest / WarehouseCapacityUpdateRequest:** provide at least one editable field. Capacity must be positive and no lower than actual inventory. Closing or maintenance must obey inventory restrictions.
- **ShipmentRequest:** customer, agent and warehouse IDs must be eligible and active. Agent must be available and free of ongoing assignments; warehouse must be OPEN with sufficient package and weight capacity.
- **ShipmentStatusUpdateRequest:** target status must be a legal next transition, and remarks are required for DELIVERY_FAILED and RETURN_IN_TRANSIT.
- **ShipmentDestinationUpdateRequest / ShipmentDetailsUpdateRequest:** location and remarks are mandatory, with at least one meaningful editable change; allowable changes depend on current lifecycle state.
- **PackageRequest / PackageUpdateRequest:** these are nested in shipment creation and shipment detail update, not standalone POST or PATCH package endpoints.
- **PaymentProcessRequest:** true models success, false models failure; both are successful requests if otherwise eligible, even if the simulated payment outcome is FAILED.
- **AiAssistantRequest:** only authorized read-only logistics assistance. Never send credentials or personal information in prompts.

## 7. Response data schemas

The table in section 4 identifies the type inside `data` for each successful API. The following is the exact DTO field inventory, not a guarantee that every field is non-null for every role or lifecycle state. Java numbers are JSON numbers, booleans are JSON booleans, date/time and enum values are strings, DTOs are nested objects, and lists are arrays.

### AccountResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `email` | `String` |
| `role` | `UserRole` |
| `active` | `boolean` |
| `passwordChangeRequired` | `boolean` |
| `customerId` | `Long` |
| `deliveryAgentId` | `Long` |
| `createdAt` | `LocalDateTime` |
| `updatedAt` | `LocalDateTime` |

### AiAssistantResponse
| Field | Java type |
|---|---|
| `answer` | `String` |
| `timestamp` | `Instant` |

### AuthenticatedUserResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `email` | `String` |
| `role` | `UserRole` |
| `active` | `boolean` |
| `passwordChangeRequired` | `boolean` |
| `customerId` | `Long` |
| `deliveryAgentId` | `Long` |

### CustomerResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `name` | `String` |
| `email` | `String` |
| `contact` | `String` |
| `address` | `String` |

### DeliveryAgentResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `name` | `String` |
| `email` | `String` |
| `contact` | `String` |
| `vehicleNumber` | `String` |
| `vehicleType` | `VehicleType` |
| `licenseNumber` | `String` |
| `availabilityStatus` | `boolean` |
| `rating` | `Double` |
| `active` | `boolean` |

### LoginResponse
| Field | Java type |
|---|---|
| `accessToken` | `String` |
| `tokenType` | `String` |
| `expiresIn` | `long` |
| `user` | `AuthenticatedUserResponse` |

### PackageResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `shipmentId` | `Long` |
| `packageType` | `PackageType` |
| `packageCount` | `Integer` |
| `fragile` | `Boolean` |
| `length` | `BigDecimal` |
| `width` | `BigDecimal` |
| `height` | `BigDecimal` |
| `description` | `String` |

### PaymentResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `shipmentId` | `Long` |
| `amount` | `BigDecimal` |
| `paymentMethod` | `PaymentMethod` |
| `paymentStatus` | `PaymentStatus` |
| `transactionReference` | `String` |
| `paidAt` | `LocalDateTime` |
| `createdAt` | `LocalDateTime` |
| `updatedAt` | `LocalDateTime` |

### PublicTrackingResponse
| Field | Java type |
|---|---|
| `trackingNo` | `String` |
| `status` | `ShipmentStatus` |
| `estimatedDeliveryDate` | `LocalDate` |
| `milestones` | `List<Milestone>` |
| `lastUpdatedAt` | `LocalDateTime` |

Each Milestone has `status` (ShipmentStatus) and `eventTimestamp` (LocalDateTime).

### ShipmentResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `trackingNo` | `String` |
| `source` | `String` |
| `destination` | `String` |
| `weight` | `BigDecimal` |
| `senderName` | `String` |
| `senderContact` | `String` |
| `pickupAddress` | `String` |
| `pickupPincode` | `String` |
| `receiverName` | `String` |
| `receiverContact` | `String` |
| `deliveryAddress` | `String` |
| `deliveryPincode` | `String` |
| `deliveryDate` | `LocalDate` |
| `status` | `ShipmentStatus` |
| `customerId` | `Long` |
| `customerName` | `String` |
| `deliveryAgentId` | `Long` |
| `deliveryAgentName` | `String` |
| `warehouseId` | `Long` |
| `warehouseName` | `String` |
| `warehouseCode` | `String` |
| `packageEntity` | `PackageResponse` |
| `payment` | `PaymentResponse` |
| `trackingHistory` | `List<TrackingHistoryResponse>` |
| `warehouseOccupied` | `Boolean` |
| `createdAt` | `LocalDateTime` |
| `updatedAt` | `LocalDateTime` |
| `pickedUpAt` | `LocalDateTime` |
| `deliveredAt` | `LocalDateTime` |
| `cancelledAt` | `LocalDateTime` |
| `cancellationReason` | `String` |
| `specialInstructions` | `String` |

### TrackingHistoryResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `shipmentId` | `Long` |
| `trackingNo` | `String` |
| `location` | `String` |
| `remarks` | `String` |
| `previousStatus` | `ShipmentStatus` |
| `status` | `ShipmentStatus` |
| `eventTimestamp` | `LocalDateTime` |

### WarehouseResponse
| Field | Java type |
|---|---|
| `id` | `Long` |
| `warehouseName` | `String` |
| `warehouseCode` | `String` |
| `email` | `String` |
| `contact` | `String` |
| `address` | `String` |
| `city` | `String` |
| `state` | `String` |
| `pincode` | `String` |
| `capacity` | `Integer` |
| `capacityWeight` | `BigDecimal` |
| `currentOccupancy` | `Integer` |
| `currentWeight` | `BigDecimal` |
| `operationalStatus` | `WarehouseStatus` |
| `active` | `Boolean` |
| `createdAt` | `LocalDateTime` |
| `updatedAt` | `LocalDateTime` |

### Example login result

The JWT below is an intentional placeholder, not a usable token.


```json
{
  "statusCode": 200,
  "message": "Login successful",
  "data": {
    "accessToken": "{{accessToken}}",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "user": {
      "id": 1,
      "email": "admin.demo@example.com",
      "role": "ADMIN",
      "active": true,
      "passwordChangeRequired": false,
      "customerId": null,
      "deliveryAgentId": null
    }
  }
}
```

### Example public tracking result

Synthetic tracking number and milestones for illustration; replace them with real demo values returned by your own database.


```json
{
  "statusCode": 200,
  "message": "Tracking information fetched successfully",
  "data": {
    "trackingNo": "CLTS-20261230-000000000001",
    "status": "IN_TRANSIT",
    "estimatedDeliveryDate": "2027-01-05",
    "milestones": [
      {
        "status": "ORDER_PLACED",
        "eventTimestamp": "2026-12-30T12:00:00"
      },
      {
        "status": "PICKUP_SCHEDULED",
        "eventTimestamp": "2026-12-30T12:15:00"
      },
      {
        "status": "PICKED_UP",
        "eventTimestamp": "2026-12-30T13:00:00"
      },
      {
        "status": "IN_WAREHOUSE",
        "eventTimestamp": "2026-12-30T14:00:00"
      },
      {
        "status": "IN_TRANSIT",
        "eventTimestamp": "2026-12-30T15:00:00"
      }
    ],
    "lastUpdatedAt": "2026-12-30T15:00:00"
  }
}
```

### Data visibility

- Account DTOs omit password hashes and token versions. `LoginResponse` returns a JWT, expiry (seconds), token type and current user metadata.
- A delivery agent sees a role-filtered shipment view, not unrestricted customer/payment/internal data. Basic tracking, status, weight and key dates may be visible; route and warehouse data depend on shipment state. Sender details are exposed only for relevant pickup/return stages; receiver details only for relevant transit/delivery stages. Package description and tracking location/remarks are withheld from agents by the applicable response mapping.
- Public tracking exposes only the tracking number, status, estimated delivery date, status/time milestones and last updated timestamp. Unlike the protected tracking API, it does not return names, contact/address details, payment amounts, warehouse or agent data.
- String responses are simple messages; inspect both the top-level message and the data value.

## 8. Enums

Use these exact source-defined values (uppercase). Some string inputs are normalized by service methods; use canonical form regardless.

| Type | Values |
|---|---|
| PackageType | `DOCUMENT`, `ELECTRONICS`, `CLOTHING`, `FOOD`, `MEDICINE`, `HOUSEHOLD`, `OTHER` |
| PaymentMethod | `UPI`, `CARD`, `CASH`, `NET_BANKING` |
| PaymentStatus | `PENDING`, `SUCCESS`, `FAILED`, `REFUNDED`, `CANCELLED` |
| ShipmentStatus | `ORDER_PLACED`, `PICKUP_SCHEDULED`, `PICKED_UP`, `IN_WAREHOUSE`, `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `DELIVERED`, `CANCELLED`, `DELIVERY_FAILED`, `RETURN_IN_TRANSIT`, `RETURNED` |
| UserRole | `ADMIN`, `OPERATIONS_MANAGER`, `CUSTOMER`, `DELIVERY_AGENT` |
| VehicleType | `BIKE`, `CAR`, `VAN`, `TRUCK` |
| WarehouseStatus | `OPEN`, `CLOSED`, `MAINTENANCE` |

## 9. Business operations and lifecycle

### Shipment lifecycle

```mermaid
flowchart TD
    A[ORDER_PLACED] --> B[PICKUP_SCHEDULED]
    B --> C[PICKED_UP]
    C --> D[IN_WAREHOUSE]
    D --> E[IN_TRANSIT]
    E --> F[OUT_FOR_DELIVERY]
    F --> G[DELIVERED]
    F --> H[DELIVERY_FAILED]
    H --> F
    H --> I[RETURN_IN_TRANSIT]
    I --> J[RETURNED]
    A --> K[CANCELLED]
    B --> K
```

- Cancellation is a dedicated PATCH or logical DELETE operation, not an arbitrary status patch. DELIVERED, CANCELLED and RETURNED are terminal.
- Staff can perform permitted transitions. Assigned delivery agents can request only PICKED_UP, OUT_FOR_DELIVERY, DELIVERED or DELIVERY_FAILED, subject to the legal transition and assignment check.
- Shipment creation reserves the agent; actual warehouse package/weight occupancy is accounted for at IN_WAREHOUSE and released when leaving the warehouse. Use warehouse capacity and agent availability states to verify the transaction.
- Reassign warehouse only in ORDER_PLACED, PICKUP_SCHEDULED or PICKED_UP. Agent reassignment requires a nonterminal shipment and different eligible available agent.
- Destination updates are allowed through IN_WAREHOUSE. Physical weight/package amendments are restricted to ORDER_PLACED or PICKUP_SCHEDULED; administrative delivery date/instructions can additionally be modified in PICKED_UP, IN_WAREHOUSE and IN_TRANSIT.
- Booking price calculation is base 50 + 30 per unit of shipment weight + 100 if fragile, rounded to two decimal places (INR in project examples). Pending/failed payment can be recalculated subject to service rules; settled financial records must not be repriced.
- Delivery releases the agent. CASH pending payment is settled upon successful delivery; noncash shipment must have successful payment before delivery.
- Package, payment and history associations are managed by shipment business operations; no independent arbitrary create/delete endpoints exist for these records.

### Payment simulation

- Feature gate `courier.payment.simulation.enabled` (Docker env `DOCKER_COURIER_PAYMENT_SIMULATION_ENABLED`) must be explicitly enabled for a controlled local demo. Disabled in the hosted demo.
- Eligible methods: UPI, CARD, NET_BANKING; CASH settlement is through delivery logic, not manual simulated processing.
- Only PENDING or FAILED eligible payments may be processed. The permitted shipment states are ORDER_PLACED, PICKUP_SCHEDULED, PICKED_UP, IN_WAREHOUSE, IN_TRANSIT, OUT_FOR_DELIVERY and DELIVERY_FAILED. DELIVERED, CANCELLED, RETURN_IN_TRANSIT and RETURNED block processing.
- Simulated success returns 200 with SUCCESS; simulated failure returns 200 with FAILED. Invalid state/association can return 409. No real payment gateway, charge, refund transaction or bank integration is present.

### Public tracking

- Tracking number format: `CLTS-yyyyMMdd-12HEX` (example: `CLTS-20261230-000000000001`).
- Unknown/invalid tracking number returns 404. Rate-limited requests return 429; the rate limit response includes Retry-After (60 seconds). Public tracking responses set Cache-Control: no-store.
- Use the actual synthetic public tracking number from your deployment, not a customer's private details.

### AI assistant

- `POST /api/ai/assistant` is registered when `courier.ai.enabled=true`; local Ollama is required with the configured model (project default `qwen3:1.7b`). Follow the setup guide for startup.
- The endpoint is protected by business-role and shipment-level authorization. Tools read shipment status/history; they do not mutate shipments, process payments or change accounts.
- Input is limited to 1,000 characters. Default guard allows five requests per account per minute and one concurrent inference globally across the application instance; limits may be configured. Rate rejection is 429; occupied inference slot or provider unavailable is 503.
- AI output is generated and may be incomplete or incorrect. Verify important facts against the authoritative shipment API/database. Hosted AI is disabled; use a local controlled demonstration.

## 10. Minimal endpoint verification sequence

Use a clean local Docker or development database with synthetic data. Do not run destructive or privileged tests against a public hosted demo.

1. Check `/actuator/health`, then enable local Swagger if needed (or use Postman).
2. Log in as the administrator; change required initial password and log in again.
3. Create a customer, agent and warehouse; save IDs from the response. Set agent availability to true.
4. Create linked CUSTOMER and DELIVERY_AGENT accounts; complete each initial password change and log in again. Confirm their role-scoped read permissions.
5. Create a shipment using those real entity IDs and a future delivery date. Save shipment ID, tracking number, package ID and payment ID.
6. Fetch shipment, package, payment and tracking history. Verify the public tracking projection.
7. Demonstrate legal shipment status transitions with staff and the authorized agent; use a CASH shipment for the basic delivery flow. Check payment settlement, warehouse inventory and agent availability.
8. In a separate eligible synthetic shipment, demonstrate cancellation or noncash simulation (only when enabled locally).
9. Verify a rejected unauthorized request, a validation failure and a conflicting transition. Test mandatory password change, logout or token expiry where appropriate.
10. Demonstrate the optional AI assistant locally and compare its answer against the shipment read API.
11. Restore safe configuration flags and remove local secret environment values from any exported collection.

## 11. Source traceability

The tables were generated from the uploaded controller source and reconciled with the Spring Security allowlist. Service rules were reviewed against the associated source. No controller behavior, configuration or Java files were modified. Counts refer to unique application HTTP method/path pairs, excluding Actuator and Swagger infrastructure. Examples are illustrative and require real synthetic IDs, eligible states and private credentials to execute. Verify current deployment availability and exact runtime JSON/error wording using Swagger or Postman when preparing the interview demo.

| Controller source | Mappings |
|---|---:|
| `AuthenticationController.java` | 4 |
| `AccountManagementController.java` | 6 |
| `CustomerController.java` | 9 |
| `DeliveryAgentController.java` | 13 |
| `WarehouseController.java` | 14 |
| `ShipmentController.java` | 18 |
| `PackageController.java` | 5 |
| `PaymentController.java` | 6 |
| `TrackingHistoryController.java` | 5 |
| `PublicTrackingController.java` | 1 |
| `LogisticsAiController.java` | 1 |

**Total: 82 application operations.**
