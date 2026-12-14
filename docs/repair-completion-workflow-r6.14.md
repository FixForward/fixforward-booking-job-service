# Repair completion workflow (R6.14)

The completion workflow is driven by the RepairJob state machine. A technician submits one immutable completion report while the job is `REPAIR_IN_PROGRESS`. The report contains work performed, itemised parts used, total repair cost and currency, and optional repair-warranty details. The technician identity is copied from the Booking assignment; callers cannot supply it.

## Submit completion report

`POST /api/v1/repair-jobs/{repairJobId}/completion-report` (requires trusted `X-Authenticated-Technician-Id` header)

```json
{
  "workPerformed": "Replaced the drain pump and tested two wash cycles.",
  "partsUsed": [
    { "partName": "Drain pump", "quantity": 1, "unitCost": 45.00 },
    { "partName": "Hose clamp", "quantity": 2, "unitCost": 3.50 }
  ],
  "repairCost": 75.00,
  "currency": "EUR",
  "warrantyApplicable": true,
  "warrantyMonths": 6,
  "warrantyTerms": "Six-month warranty on replacement pump and workmanship."
}
```

A valid report can only be submitted when the job is `REPAIR_IN_PROGRESS` and a technician is assigned. The service stores the report and itemised parts, advances the job to `REPAIR_COMPLETED`, appends status history and writes a completion event to the transactional outbox in one transaction. A second report is rejected (409) rather than silently overwriting the technician's record.

## Customer confirmation

`POST /api/v1/repair-jobs/{repairJobId}/customer-confirmation`

The authenticated API gateway must strip any client-supplied `X-Authenticated-Customer-Id` header and inject the verified customer UUID from the access token. The service compares that identity with the Booking's customer ID. The header is not an authentication mechanism by itself; the service must only be exposed behind the trusted gateway.

Optional request body:

```json
{ "notes": "Repair tested and working." }
```

Confirmation is accepted only after a completion report exists and while the job is `REPAIR_COMPLETED`. A successful confirmation advances the job to `CUSTOMER_CONFIRMATION`, records who confirmed and when, appends status history, and writes a customer-confirmed completion event to the outbox in the same transaction. Repeated confirmation by the same customer is idempotent. A different customer receives 404 to avoid disclosing another customer's job.

## Event contract

Both report submission and customer confirmation publish persistent JSON through the existing outbox to `fixforward.events`, routing key `repair-job.completion.v1`. The v1 event includes event ID/type, job/booking/repair-request/customer/provider/technician references, report content, itemised parts, repair cost/currency, warranty data and confirmation state. Consumers must deduplicate by `eventId`.

The event carries `repairRequestId`, not a product ID: the accepted quotation snapshot currently contains no product ID. The enabled completion consumer resolves the canonical mapping through Repair Request Service's internal `GET /internal/v1/repair-requests/{repairRequestId}/product-reference` endpoint using the `booking.product.read` scope. It rejects missing or mismatched request/customer references, then calls Product Service's internal history endpoint using the `product.history.write` scope. Product Service deduplicates history records by product, history type and repair-job reference. The full Docker Compose profile enables the consumer with `PRODUCT_PASSPORT_CONSUMER_ENABLED=true`; other deployments must configure the Booking OAuth2 credentials and enable the consumer explicitly.

## Validation and errors

- 201: report created and job advanced to `REPAIR_COMPLETED`.
- 200: customer confirmation recorded and job advanced to `CUSTOMER_CONFIRMATION`.
- 400: invalid request, invalid currency, negative amounts, or invalid warranty duration.
- 404: job not found or caller's customer ID does not own the booking.
- 409: report submitted in the wrong state, technician missing, duplicate report, or confirmation before report submission.
