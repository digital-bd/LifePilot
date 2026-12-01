# Phase 2 — Learning Center & Career Preparation

## Branch and safety
- Working branch: `feature/learning-career-foundation`
- Base: `feature/life-management-complete` (the current Life Management candidate)
- The existing draft PR #6 and `main` must remain untouched. Do not merge either branch without explicit approval.

## Product objective
Add online-first learning and government-job preparation capabilities without turning the Android app into a large content bundle. The app is a reader, organizer, assessment client, and offline progress store; large content and AI inference remain server-side.

## Non-negotiable constraints
1. Android only; Bengali and English UI.
2. Keep the installed APK under 20 MB. Aim for 8–9 MB where practical; report actual CI artifact size rather than promise a target.
3. Do not bundle question banks, PDFs, e-papers, textbooks, model weights, or large datasets in the APK.
4. Online content is streamed/read in-app. Explicit downloads are stored on device and must show storage usage and allow deletion.
5. Core progress, bookmarks, notes, and downloaded metadata should remain usable offline and sync when connectivity returns.
6. Never embed provider secrets or AI API keys in the APK. AI requests must go through a secured backend.
7. Use accessible, low-bandwidth screens, pagination, caching, and clear loading/error/empty states.
8. Do not make paid AI services mandatory. Provide a non-AI study path.

## Phase 2 scope

### A. Learning Center
- Subject and course catalogue with levels: School, College, University, Honours/Masters, and General Learning.
- Topic/chapter pages with structured lessons, examples, key points, and revision notes.
- Search, bookmarks, personal notes, learning history, and progress.
- Study modes: Beginner, Academic, and Exam Preparation.
- Optional AI Study Assistant, only through a backend gateway and with a normal non-AI fallback.

### B. Career & Job Preparation
- Exam catalogue: BCS, bank, primary teacher, NTRCA, and government jobs across grades 10–20; allow future categories without app updates.
- Syllabus and subject/topic mapping per exam.
- Question bank with source, exam/year, subject, topic, question type, options, correct answer, explanation, difficulty, and review status.
- Practice sessions: 10/20/50/100 question choices, topic filters, timed and untimed modes.
- Results, answer review, weak-topic analysis, saved questions, and daily challenge.
- Distinguish verified past questions from editorial practice questions; never label generated questions as official past questions.

## Suggested information model (server-owned content)
- `courses`: id, title, level, language, subject, description, publication status, version.
- `lessons`: id, course_id, title, body/content reference, order, language, version.
- `exams`: id, name, category, grade range, syllabus version, status.
- `subjects`: id, name, exam/course mappings.
- `topics`: id, subject_id, parent_id, title, order.
- `questions`: id, topic_id, exam_id, source_type, source_name, exam_year, stem, options, answer_key, explanation, difficulty, language, reviewed_at, version.
- `content_assets`: id, type (pdf/epaper/ebook/image/audio), title, storage reference, size_bytes, checksum, access policy, version.

Content records should be versioned and paginated. Large files should be stored in object storage/CDN, not Firestore documents.

## Suggested local progress model
Store user-specific progress locally first, then sync:
- lesson progress and last-read position;
- bookmarks and personal notes;
- question attempts and selected answers;
- practice sessions and scores;
- weak-topic counters and daily streak metadata;
- explicit download records and local file references.

Keep user progress separate from the canonical question/lesson catalogue. Avoid duplicating large question content into every user's cloud backup. Sync must be idempotent and tolerate retries/offline operation.

## Security and quality
- Publicly readable published learning content may be served from a controlled content API/CDN.
- User notes, attempts, and progress must be scoped to authenticated UID; enforce authorization on the backend, not only in the app.
- Admin/editor content publishing must be a separate privileged workflow.
- Validate question answer keys and option counts before publication.
- Add unit tests for scoring, timer boundaries, randomization, pagination/version handling, and offline retry behavior.
- Add migration tests before changing the Room schema.
- Do not put secrets in source control. The Android client must not possess admin credentials.

## Delivery sequence
1. **Foundation (this branch):** settle content contracts, local progress entities, repository boundaries, and tests before building large UI surfaces.
2. **Learning Center MVP:** catalogue, lesson reader, bookmarks, notes, progress, offline cache.
3. **Career MVP:** exam/syllabus catalogue, question bank, practice engine, results and explanations.
4. **Content operations:** secure editor/admin publishing, review workflow, versioning, CDN assets.
5. **AI and intelligence:** backend AI gateway, personalized revision suggestions, weak-topic insights; optional and cost-controlled.
6. **Hardening:** accessibility, low-bandwidth testing, offline/reconnect tests, Room migrations, physical-device QA, APK-size gate.

## Acceptance criteria before calling Phase 2 complete
- CI unit tests and debug/release builds pass.
- APK size is measured and remains below 20 MB.
- A user can browse lessons and practice questions online.
- Bookmarks, notes, lesson progress, and attempt history survive app restart and work offline.
- Sync resumes safely after reconnect without duplicate attempts.
- Downloads are explicit, measurable, removable, and never silently bundled.
- Question provenance is visible and editorial/generated questions are not misrepresented.
- Authentication and backend authorization are tested with both allowed and denied access.
- No changes are merged to `main` without the user's explicit approval.

## Implementation note
This document defines the implementation contract; it does not claim the features above are already implemented. Build the smallest tested vertical slice first and update this document as decisions are verified.
