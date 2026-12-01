# Firestore learning catalogue schema

This schema is the canonical server-side contract for the LifePilot Learning Center and Career Preparation catalogue. It describes data placement and validation; it does not claim that collections are already provisioned in a live Firebase project.

## Shared publication fields

Every public catalogue document includes:

- `publicationStatus`: `DRAFT`, `IN_REVIEW`, `PUBLISHED`, `ARCHIVED`.
- `version`: positive integer, incremented when the published content changes.
- `languageCode`: BCP-47 language tag, initially `bn` or `en`.
- `createdAt`, `updatedAt`: Firestore timestamps.
- `createdByUid`, `updatedByUid`: editor identity for audit.

Only `publicationStatus == PUBLISHED` records are public. Questions additionally require `reviewStatus == PUBLISHED`. Client applications are read-only; trusted editorial publishing must use a separately authorized workflow.

## Collections

### `courses/{courseId}`

- `title`: string
- `level`: `SCHOOL`, `COLLEGE`, `UNIVERSITY`, `HONOURS_MASTERS`, `GENERAL`
- `subject`: string
- `description`: string
- `languageCode`: string
- `version`: integer
- `order`: integer

### `lessons/{lessonId}`

- `courseId`: parent course ID
- `title`: string
- `contentReference`: reference/URL to lesson body or static asset; do not store large PDFs or binary data in Firestore
- `order`: integer
- `languageCode`: string
- shared publication fields

### `exams/{examId}`

- `name`: string
- `category`: string (e.g. BCS, BANK, PRIMARY, NTRCA, GOVT_GRADE_10_20)
- `gradeRange`: optional string
- `syllabusVersion`: optional string
- shared publication fields

### `subjects/{subjectId}`

- `name`: string
- `examIds`: array of exam IDs
- `courseIds`: array of course IDs
- `order`: integer
- shared publication fields

### `topics/{topicId}`

- `subjectId`: parent subject ID
- `parentTopicId`: optional parent topic ID
- `title`: string
- `order`: integer
- shared publication fields

### `questions/{questionId}`

- `topicId`: string
- `examId`: optional string
- `sourceType`: `VERIFIED_PAST_QUESTION`, `EDITORIAL_PRACTICE`, `AI_GENERATED`
- `sourceLabel`: source/exam label
- `examYear`: optional positive integer
- `stem`: question text
- `options`: array of at least two non-empty strings
- `correctOptionIndex`: zero-based integer within options
- `explanation`: non-empty explanation
- `difficulty`: integer 1–5
- `languageCode`: string
- `reviewStatus`: `DRAFT`, `NEEDS_REVIEW`, `APPROVED`, `PUBLISHED`, `REJECTED`, `ARCHIVED`
- `provenance`: `VERIFIED_OFFICIAL_PAST_QUESTION`, `EDITORIAL_PRACTICE`, `AI_ASSISTED_PRACTICE`
- `sourceReferences`: array of source title, HTTPS URL, source type and access timestamp
- `reviewAudit`: reviewer UID, review timestamp and decision note
- `publishedAt`: timestamp when published
- shared publication fields

A verified past question must identify its exam, source label and exam year. AI-assisted questions must never be labelled as official past questions. A valid source URL alone is not human approval.

### `content_assets/{assetId}`

- `title`: string
- `type`: `PDF`, `EPAPER`, `EBOOK`, `IMAGE`, `AUDIO`
- `publicPath`: public Firebase Hosting path/URL
- `sizeBytes`: positive integer
- `checksumSha256`: string
- `languageCode`: string
- shared publication fields

Binary files remain in static hosting/object storage, never in Firestore documents.

## Query and pagination contract

- Every client catalogue query must filter by `publicationStatus == PUBLISHED`.
- Question queries must also filter by `reviewStatus == PUBLISHED`.
- Sort by `version` ascending, then document ID ascending for stable pagination.
- Page size is 1–100; the app defaults to 20.
- Cursor is an opaque, URL-safe token encoding the last document's `version` and document ID. Both values are required because the query orders by `version` and then document ID; the client must not treat the cursor as a bare document ID.
- Incremental refresh may filter by `version > updatedAfterVersion`.
- The app must handle missing/archived records, network errors and empty pages without inventing placeholder content.

Composite indexes are declared in `firestore.indexes.json` and registered through `firebase.json`.

## Security boundary

- Firestore rules permit public reads only for published catalogue documents; questions also require published editorial review.
- Client writes to canonical catalogue collections are denied.
- User progress, notes, bookmarks and attempts remain under UID-scoped paths.
- Editorial publishing must run through a trusted, privileged workflow; no admin SDK credentials or service-account keys belong in the APK or public repository.

## Operational note

The schema and indexes are version-controlled configuration. They are not deployed to a live Firebase project until the project is provisioned and an authorized deployment is run. Use the Firestore Emulator rules tests in CI before any production deployment.
