# LifePilot — No-card Firebase content and hosting architecture

## Decision
LifePilot will use the existing Firebase project as its primary cloud platform. Supabase and Cloudflare R2 are not part of this phase.

- Firebase Authentication: user identity.
- Cloud Firestore: structured catalogue, published questions, exam schedules and per-user cloud data.
- Firebase Hosting (Spark): public static files such as PDFs, e-books, e-papers, covers and images, within current free quotas.
- GitHub: source control and reviewed deployment source.
- Room: local-first progress, notes, bookmarks, attempts and download records.
- External AI: initially used by editors for research and draft preparation. No AI key in the Android app.

This document defines the target architecture. It does not claim that Hosting is deployed or that a live catalogue exists.

## Data placement

| Data | Canonical location | Notes |
|---|---|---|
| Account identity | Firebase Authentication | Never store passwords in Firestore |
| Public courses, lessons, subjects, topics | Firestore | Paginated and versioned |
| Published questions and explanations | Firestore | Provenance and review status required |
| Exam catalogue and weekly test metadata | Firestore | Publication status and schedule |
| User profile/cloud progress | Firestore under UID-scoped paths | User can access only own records |
| PDFs, e-books, e-papers, images | Firebase Hosting | Public assets only |
| Personal notes, attempts, bookmarks, progress | Room first; sync to Firestore | Offline-first and UID-scoped |
| Android/admin source code | GitHub | No secrets in repository |

Firestore stores metadata and URLs, not binary file contents. Each asset record should include title, type, public URL/path, byte size, checksum, language, publication status and version.

## Hosting asset publishing flow

1. An authorized editor prepares a file and metadata.
2. The reviewed file is added to the controlled Hosting public directory in the repository.
3. A controlled deployment publishes the static site to Firebase Hosting after project ID and deployment credentials are configured.
4. The deployed file receives a public HTTPS URL.
5. The matching metadata is published in Firestore.
6. The Android app reads metadata and opens the asset URL in an in-app reader or compatible viewer.
7. Explicit downloads are stored in app-managed device storage and can be removed by the user.

Firebase Hosting deployment is a build/deploy operation, not an arbitrary object-storage upload API. Do not expose deployment credentials to the Android app. A future CMS may prepare a reviewed content bundle and trigger a protected deployment, but this is not implemented yet.

## Free-tier constraints

- Firebase Hosting Spark has finite storage and monthly transfer quotas. Monitor actual usage; service may be restricted when quotas are exceeded.
- Firestore has finite daily free quotas. Use pagination, query limits, caching and appropriate indexes.
- Free quota does not mean unlimited or guaranteed permanent free hosting.
- Hosting files are public. Never place private user documents, personal records, unreleased exam papers or assets without publication rights there.
- GitHub is source control, not private file storage or a high-volume general-purpose CDN.
- Keep all large content out of the Android APK.

## Firestore content model

Recommended top-level collections (final rules must be tested in Firebase Emulator before deployment):

- `subjects/{subjectId}`: title, language, description, order, status, version.
- `topics/{topicId}`: subjectId, parentTopicId, title, order, status, version.
- `courses/{courseId}`: title, level, language, subjectIds, description, status, version.
- `lessons/{lessonId}`: courseId, title, content or asset reference, order, language, status, version.
- `exams/{examId}`: title, category, gradeRange, syllabusVersion, status.
- `questions/{questionId}`: topicId, examId, provenance, source metadata, stem, options, answerKey, explanation, difficulty, language, reviewStatus, version, publishedAt.
- `weeklyTests/{testId}`: title, questionIds or controlled test blueprint, opensAt, closesAt, durationSeconds, status, version.
- `contentAssets/{assetId}`: title, type, publicPath, publicUrl, sizeBytes, checksum, language, status, version.

Avoid large unbounded arrays and documents. For long tests, prefer a test blueprint or bounded question-reference documents with pagination. Do not expose answer keys to an active test client before submission if test integrity matters; this requires a trusted backend design before live timed exams.

## AI-assisted question workflow

Initial no-card workflow:
1. Editor supplies topic, exam category, language, difficulty and requested count to an external AI research tool.
2. AI drafts questions and includes source title, URL, access date, source type, rationale and uncertainty notes.
3. Drafts remain private and are imported/reviewed by an editor.
4. Reviewer checks facts, answer key, ambiguity, duplication, currentness and copyright/reuse permissions.
5. Only approved records are published to Firestore.

Provenance values must distinguish:
- `verified_official_past_question`: verified against an official past paper.
- `editorial_practice`: newly written by an editor.
- `ai_assisted_practice`: AI-assisted original practice item, human-reviewed.

Never label generated practice as an official past question. Preserve sources, review status, reviewer, reviewedAt, version and correction history. If sources disagree or cannot be verified, hold the question.

Automated in-app AI research requires a trusted server-side gateway, provider credentials and cost/abuse controls. Do not put AI keys in the APK or public Firestore. Do not assume Cloud Functions or any AI backend can run without billing; verify the current plan requirements before enabling automation. Until then, use external AI-assisted drafting plus human-reviewed import.

## Security principles

- Public clients may read only published public catalogue records.
- Public clients must not create/update/delete canonical questions, answers, exams or publication status.
- Admin/editor privileges must be enforced by trusted server-side authorization, not by hiding UI buttons.
- User-specific records must be scoped to authenticated UID.
- Never expose service-account credentials, Firebase Admin credentials, GitHub deployment tokens or AI keys in the app or public repository.
- Test allowed and denied access in Firebase Emulator before deployment.
- Do not loosen the existing Firestore rules until an explicit, tested role model exists.

## Delivery order

1. Preserve current Room-first progress and existing app features.
2. Add Hosting configuration and a harmless public landing page.
3. Define Firestore catalogue schemas and secure rules; test with Emulator.
4. Deploy a tiny sample asset only after Firebase project ID and deployment credentials are safely configured.
5. Build a read-only paginated catalogue client and in-app PDF/asset opening.
6. Build editor/admin content preparation and human review workflow.
7. Add reviewed question publishing and weekly test metadata.
8. Evaluate a secure AI gateway only after confirming sustainable plan and cost requirements.

## Not implemented yet
Hosting has not been initialized or deployed; no files have been published; Firestore catalogue collections/rules are not live; admin CMS, question import, automated AI, weekly tests and remote PDF reader are not yet implemented. Physical-device and quota validation remain required.
