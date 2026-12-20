# Rental availability

`GET /api/v1/items/{itemId}` reports whether an active item is available today in Asia/Seoul; the endpoint has no requested-period input.

- `PENDING` and `APPROVED` rentals block every calendar day from `desired_pickup_date` through `expected_return_date`, inclusive.
- `RENTED` blocks availability until its status changes to `RETURNED`, including when the expected return date has passed.
- `RETURNED`, `REJECTED`, and `CANCELLED` rentals do not block availability.
- An item is rentable only when its operation status is `ACTIVE` and no blocking rental applies.
- A rental period must have `desired_pickup_date <= expected_return_date`.
