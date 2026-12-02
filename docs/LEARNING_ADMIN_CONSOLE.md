# Learning & Career Admin Console

## Purpose
Provide an authenticated, in-app administration area for the Learning & Career Preparation catalogue. Public users can only read published content. Only trusted administrators can create, edit, review, publish, archive, or permanently delete catalogue records.

## Security boundary (non-negotiable)
- The Android app must never contain a service-account key, Admin SDK credential, API secret, or hard-coded administrator password.
- Admin visibility is driven by a Firebase Authentication custom claim: `admin == true`.
- Firestore rules must check the verified custom claim for every privileged write. A user profile field or client-side boolean is never an authorization source.
- Ordinary users may read only records with `publicationStatus == PUBLISHED`; questions additionally require `reviewStatus == PUBLISHED`.
- Admin writes and destructive deletes should go through a trusted server-side publisher (Cloud Functions / Admin SDK) or equivalent authenticated privileged backend. Do not loosen Firestore rules to allow arbitrary client writes.
- Keep an audit trail for create, edit, review, publish, archive, and delete actions: actor UID, timestamp, action, collection, document ID, previous/new version, and reason.
- Require a confirmation step for permanent deletion. Prefer archive/soft-delete first.

## Admin console sections
1. Overview: draft, awaiting review, published, archived counts and recent activity.
2. Courses & lessons: create/edit course metadata, lesson text or hosted content reference, ordering, language, and status.
3. Career exams: exam name, category, grade range, syllabus version, subjects and topics.
4. Question bank: question stem, options, correct answer, explanation, difficulty, topic/exam mapping, provenance and source references.
5. Content library: PDF/e-book/e-paper/image metadata and hosted asset references; files stay in object storage/CDN, not Firestore documents or the APK.
6. Review queue: approve, reject with reason, request correction, then publish.
7. Sample content: identify all starter records as DEMO; filter them, bulk-archive or delete them, and replace them with real reviewed content.
8. Admin activity: searchable audit log and current publishing status.

## Content lifecycle
`DRAFT -> NEEDS_REVIEW -> APPROVED -> PUBLISHED -> ARCHIVED`
A reviewer may move a draft to `REJECTED` with a reason. Only an authorized publisher may transition approved content to published. Publishing increments the version and records publication metadata. Revisions to published content should create a new version or return to draft/review; do not silently overwrite the public version.

## Collections and required fields
- `courses`: title, level, subject, description, languageCode, publicationStatus, contentOrigin (DEMO/EDITORIAL), version, createdBy, createdAt, updatedAt.
- `lessons`: courseId, title, contentReference or body, order, languageCode, publicationStatus, contentOrigin, version.
- `exams`: name, category, gradeRange, syllabusVersion, languageCode, publicationStatus, contentOrigin, version.
- `subjects`: name, examIds/courseIds, languageCode, publicationStatus, contentOrigin, version.
- `topics`: subjectId, parentTopicId, title, order, languageCode, publicationStatus, contentOrigin, version.
- `questions`: topicId, examId, sourceType, sourceLabel, examYear, stem, options, correctOptionIndex, explanation, difficulty, languageCode, reviewStatus, publicationStatus, contentOrigin, sourceReferences, reviewAudit, version.
- `content_assets`: type, title, storageProvider, storagePath/url, mimeType, sizeBytes, languageCode, publicationStatus, contentOrigin, version.
- `admin_audit_logs`: actorUid, action, collection, documentId, timestamp, reason, previousVersion, newVersion.

## Starter/demo content rules
- Starter records must carry `contentOrigin: DEMO` and a visible `ডেমো কনটেন্ট` / `Demo content` label.
- Demo questions must use `sourceType: EDITORIAL_PRACTICE`, never `VERIFIED_PAST_QUESTION`.
- Demo content is not evidence of official syllabus, exam dates, or past-paper provenance.
- Admin can bulk-select DEMO records and archive/delete them after replacement content is reviewed.
- Seed script must be idempotent: deterministic document IDs, create only if absent, and never overwrite an administrator's edits.

## Release gates
- Verify admin and non-admin custom-claim behavior in Firebase Emulator tests.
- Verify public users cannot write, publish, or delete.
- Verify admin cannot bypass question validation or review requirements.
- Verify DEMO labels appear in the app.
- Verify all three catalogue areas return real published records from Firestore.
- Verify app remains usable when the catalogue is empty/offline and reports errors distinctly from empty states.
- Build and test the Android APK; report actual artifact size. Keep Life Management modules unchanged.
