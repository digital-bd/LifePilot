# LifePilot — No-card content and file hosting architecture

## Decision
For the current no-payment-card constraint, keep the existing Firebase project as the primary application backend and do not introduce Supabase or Cloudflare R2.

- Firebase Authentication: account identity.
- Cloud Firestore: structured application data and published catalogue metadata.
- Firebase Hosting (Spark): public, static learning assets such as PDFs, e-books, e-papers, covers and images, subject to current Hosting quotas.
- GitHub: source control and controlled deployment of the static Hosting files.
- Room: local-first user progress, notes, bookmarks, attempts and download records.
- External AI tools: editorial research and draft generation may be used manually at first. Do not call paid AI APIs from the Android client and do not embed API keys.

This is a phased architecture decision, not a claim that Hosting or the content catalogue has already been provisioned.

## Data placement

| Data | Canonical location | Notes |
|---|---|---|
| Accounts and identity | Firebase Authentication | No passwords stored in Firestore |
| Public courses, lessons, subjects, topics | Firestore | Paginated, versioned documents |
| Published questions and answer explanations | Firestore | Separate verified past questions from editorial/AI-assisted practice |
| Exam catalogue and weekly test metadata | Firestore | Publication status and schedule |
| User profile and cloud progress | Firestore under UID-scoped paths | Users may access only their own records |
| PDFs, e-books, e-papers, images | Firebase Hosting | Public static assets only; never private user uploads |
| Local notes, attempts, bookmarks, progress | Room first; sync metadata/data to Firestore | Offline-first and UID-scoped |
| App and admin-panel source | GitHub | Never store secrets in the repository |

Firestore documents should contain metadata and asset URLs, not binary file contents. Every asset record should include title, type, public URL/path, byte size, checksum, language, publication status and version.

## Static asset publishing flow

1. An authorized editor prepares a PDF/image and its metadata.
2. The file is added to the controlled Hosting content directory in the repository.
3. A reviewed GitHub commit triggers the Hosting deployment workflow after Firebase project setup and deployment credentials are configured.
4. The deployment produces a public HTTPS asset URL.
5. An admin/editor publishes the matching metadata record in Firestore.
6. The Android app reads metadata from Firestore and opens the HTTPS asset URL in an in-app reader or browser/PDF viewer.
7. Explicit downloads are stored in app-managed device storage and can be removed by the user.

Do not promise an in-app arbitrary file upload to Firebase Hosting. Hosting deployment is a build/deploy operation, not an object-storage upload API. A future CMS may prepare a reviewed content bundle and trigger a protected deployment workflow, but it must not expose deployment credentials to the Android app.

## Free-tier and operational constraints

- Firebase Hosting Spark currently has published no-cost quotas; monitor storage and monthly data transfer. If a quota is exceeded, service availability may be restricted until the next billing period.
- Firestore has daily free quotas. Use pagination, query limits, caching, indexes and avoid per-item listeners for large catalogues.
- Do not assume a free quota means unlimited or permanent free hosting.
- Hosting assets are public by design. Do not place private documents, personal records, unreleased exam papers or licensed files there without publication rights.
- Do not use GitHub Pages as a substitute for private file storage or a high-volume general-purpose download CDN.
- Add an asset size budget, checksum validation, duplicate detection and a content inventory before deployment.
- Keep the Android APK free of large content files.

## AI-assisted question editorial workflow

Initial no-card phase:
1. An editor enters a topic, exam category, language, difficulty and requested question count into an external AI research tool.
2. The tool researches allowed, trustworthy sources and returns draft questions with source title, URL, access date, source type, answer rationale and uncertainty notes.
3. Drafts are imported/reviewed by an editor; no draft is publicly visible.
4. Reviewers check factual correctness, answer key, ambiguity, duplication, currentness and reuse/copyright permissions.
5. Only approved records are published to Firestore.

Question provenance must distinguish:
- verified_official_past_question: verified against an official past paper;
- editorial_practice: newly written by an editor;
- ai_assisted_practice: AI-assisted original practice item, human-reviewed.

Never label AI-generated practice as an official past question. Preserve source links, review status, reviewer, reviewed_at, version and correction history. If sources disagree or cannot be verified, hold the item rather than publishing it.

Automated in-app AI research/generation requires a trusted server-side gateway, provider credentials and abuse/cost controls. Do not put AI keys in the APK or public Firestore. Firebase Cloud Functions/other server-side execution and provider billing requirements must be checked before selecting a no-card automation route. Until then, external AI-assisted drafting plus human-reviewed import is the safe initial workflow.

## Security rules principles

- Public clients can read only published public catalogue documents.
- Public clients cannot create/update/delete canonical questions, answers, exams or publication status.
- Admin/editor permissions must be enforced by trusted server-side authorization, not by hiding buttons in the UI.
- User-specific records must be scoped to the authenticated UID.
- Never expose service-account credentials, Firebase Admin SDK credentials, GitHub deployment tokens or AI API keys in the app, Firestore documents or public repository.
- Test both allowed and denied access in the Firestore Emulator before deployment.

## Delivery order

1. Preserve current Room-first progress and existing app features.
2. Define Firestore catalogue schemas and security rules; test them in Emulator.
3. Provision Firebase Hosting for public static assets without enabling billing.
4. Add controlled GitHub deployment for a tiny sample asset; verify the deployed URL and quota visibility.
5. Build a read-only paginated catalogue client and in-app PDF/asset opening.
6. Build admin/editor content preparation and human review workflow.
7. Add reviewed question publishing and weekly test metadata.
8. Evaluate a secure AI gateway only after confirming a sustainable no-card or affordable backend option.

## Not yet implemented
This document records the approved target architecture only. It does not mean Firebase Hosting has been initialized, files have been deployed, Firestore content collections or rules have been added, the admin CMS exists, AI automation is connected, or the app has passed device testing.
