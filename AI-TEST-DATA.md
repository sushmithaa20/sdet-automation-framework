# AI-generated booking data

## Request and output

For this assignment, the Copilot SDK assistant was asked to generate two non-sensitive booking templates and negative API scenarios for Restful Booker. Its generated output is saved in `src/test/resources/testdata/ai-booking-data.json`; this is the exact fixture consumed by the tests. No external AI API is called during execution.

The generated negative scenarios cover an unknown booking ID, unauthorized update, unauthorized deletion, and malformed JSON. Expected status codes were checked against the public service. The test re-reads the booking after unauthorized requests to check for unintended changes.

## Validation and use

Before creating a booking, `AiBookingData` validates the JSON structure, required non-blank fields, positive price, boolean deposit, ISO dates and date order. It also checks the negative cases and status expectations against explicitly defined values. Invalid input fails the scenario rather than being silently corrected. A random suffix is added to each template's names at runtime.

The validated fixture is saved as `target/ai-data/ai-booking-data.json` during API execution. This artifact records the AI output, not the dynamically generated suffixes or credentials. AI-generated suggestions and observed API behavior still require human review; the validation is not a security or correctness proof for arbitrary AI output.
