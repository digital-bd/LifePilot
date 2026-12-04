import { initializeApp } from "firebase-admin/app";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";

initializeApp();
const db = getFirestore();
const ALLOWED = new Set(["courses", "lessons", "exams", "subjects", "topics", "questions", "content_assets"]);
const STATUSES = new Set(["DRAFT", "NEEDS_REVIEW", "APPROVED", "PUBLISHED", "REJECTED", "ARCHIVED"]);

function requireAdmin(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "সাইন ইন করুন।");
  if (request.auth.token.admin !== true) throw new HttpsError("permission-denied", "শুধু অনুমোদিত অ্যাডমিন এই কাজ করতে পারবেন।");
  return request.auth.uid;
}
function cleanString(value, field, max = 300) {
  if (typeof value !== "string" || !value.trim() || value.length > max) {
    throw new HttpsError("invalid-argument", field + " সঠিকভাবে দিতে হবে।");
  }
  return value.trim();
}
function toCallableValue(value) {
  if (value === null || value === undefined) return value ?? null;
  if (value && typeof value.toDate === "function") return value.toDate().toISOString();
  if (Array.isArray(value)) return value.map(toCallableValue);
  if (typeof value === "object") return Object.fromEntries(
    Object.entries(value).map(([key, child]) => [key, toCallableValue(child)])
  );
  return value;
}

function validateDocument(collection, data) {
  if (!data || typeof data !== "object" || Array.isArray(data)) throw new HttpsError("invalid-argument", "কনটেন্ট অবজেক্ট প্রয়োজন।");
  const common = ["languageCode", "publicationStatus", "contentOrigin", "version"];
  for (const key of common) if (!(key in data)) throw new HttpsError("invalid-argument", key + " আবশ্যক।");
  if (!["bn", "en"].includes(data.languageCode)) throw new HttpsError("invalid-argument", "languageCode bn অথবা en হবে।");
  if (!STATUSES.has(data.publicationStatus)) throw new HttpsError("invalid-argument", "অবৈধ publicationStatus।");
  if (!["DEMO", "EDITORIAL", "VERIFIED_SOURCE"].includes(data.contentOrigin)) throw new HttpsError("invalid-argument", "অবৈধ contentOrigin।");
  if (!Number.isInteger(data.version) || data.version < 1) throw new HttpsError("invalid-argument", "version কমপক্ষে ১ হতে হবে।");
  if (collection === "questions") {
    for (const key of ["topicId", "sourceType", "stem", "options", "correctOptionIndex", "explanation", "reviewStatus", "difficulty"]) {
      if (!(key in data)) throw new HttpsError("invalid-argument", key + " আবশ্যক।");
    }
    if (!Array.isArray(data.options) || data.options.length < 2 || data.options.some(x => typeof x !== "string" || !x.trim())) throw new HttpsError("invalid-argument", "কমপক্ষে দুটি বৈধ অপশন প্রয়োজন।");
    if (!Number.isInteger(data.correctOptionIndex) || data.correctOptionIndex < 0 || data.correctOptionIndex >= data.options.length) throw new HttpsError("invalid-argument", "সঠিক উত্তরের অপশন নির্বাচন করুন।");
    if (!["VERIFIED_PAST_QUESTION", "EDITORIAL_PRACTICE", "AI_GENERATED"].includes(data.sourceType)) throw new HttpsError("invalid-argument", "অবৈধ প্রশ্নের উৎস।");
    if (data.sourceType === "VERIFIED_PAST_QUESTION" && (!data.examId || !data.sourceLabel || !Number.isInteger(data.examYear))) throw new HttpsError("failed-precondition", "বিগত বছরের প্রশ্ন প্রকাশে পরীক্ষা, উৎস ও সাল আবশ্যক।");
    if (data.contentOrigin === "DEMO" && data.sourceType === "VERIFIED_PAST_QUESTION") throw new HttpsError("failed-precondition", "ডেমো প্রশ্নকে বিগত বছরের প্রশ্ন হিসেবে দেখানো যাবে না।");
  }
}
export const adminListContent = onCall(async request => {
  requireAdmin(request);
  const collection = cleanString(request.data?.collection, "collection", 40);
  if (!ALLOWED.has(collection)) throw new HttpsError("invalid-argument", "এই কনটেন্ট বিভাগ অনুমোদিত নয়।");
  const snap = await db.collection(collection).orderBy("version", "desc").limit(100).get();
  return { items: snap.docs.map(d => toCallableValue({ id: d.id, ...d.data() })) };
});
export const adminSaveContent = onCall(async request => {
  const uid = requireAdmin(request);
  const collection = cleanString(request.data?.collection, "collection", 40);
  const id = cleanString(request.data?.id, "id", 120);
  if (!ALLOWED.has(collection) || id.includes("/")) throw new HttpsError("invalid-argument", "অবৈধ কনটেন্ট পরিচিতি।");
  const data = request.data?.content;
  validateDocument(collection, data);
  if (data.publicationStatus === "PUBLISHED" && collection === "questions" && data.reviewStatus !== "APPROVED" && data.reviewStatus !== "PUBLISHED") {
    throw new HttpsError("failed-precondition", "প্রশ্ন প্রকাশের আগে মানব সম্পাদকীয় অনুমোদন প্রয়োজন।");
  }
  const ref = db.collection(collection).doc(id);
  await db.runTransaction(async tx => {
    const before = await tx.get(ref);
    const previousVersion = before.exists ? (before.get("version") || 0) : 0;
    const next = { ...data, updatedAt: FieldValue.serverTimestamp(), updatedBy: uid, createdBy: before.exists ? before.get("createdBy") || uid : uid, createdAt: before.exists ? before.get("createdAt") || FieldValue.serverTimestamp() : FieldValue.serverTimestamp() };
    if (next.publicationStatus === "PUBLISHED") next.publishedAt = FieldValue.serverTimestamp();
    tx.set(ref, next);
    const log = db.collection("admin_audit_logs").doc();
    tx.set(log, { actorUid: uid, action: before.exists ? "UPDATE" : "CREATE", collection, documentId: id, timestamp: FieldValue.serverTimestamp(), previousVersion, newVersion: data.version });
  });
  return { ok: true, id };
});
export const adminArchiveOrDeleteContent = onCall(async request => {
  const uid = requireAdmin(request);
  const collection = cleanString(request.data?.collection, "collection", 40);
  const id = cleanString(request.data?.id, "id", 120);
  const action = request.data?.action;
  if (!ALLOWED.has(collection) || id.includes("/") || !["ARCHIVE", "DELETE"].includes(action)) throw new HttpsError("invalid-argument", "অবৈধ অনুরোধ।");
  if (action === "DELETE" && request.data?.confirmId !== id) throw new HttpsError("failed-precondition", "স্থায়ীভাবে মুছতে আইডি পুনরায় নিশ্চিত করুন।");
  const ref = db.collection(collection).doc(id);
  await db.runTransaction(async tx => {
    const before = await tx.get(ref);
    if (!before.exists) throw new HttpsError("not-found", "কনটেন্ট পাওয়া যায়নি।");
    if (action === "ARCHIVE") tx.update(ref, { publicationStatus: "ARCHIVED", archivedAt: FieldValue.serverTimestamp(), updatedBy: uid });
    else tx.delete(ref);
    tx.set(db.collection("admin_audit_logs").doc(), { actorUid: uid, action, collection, documentId: id, timestamp: FieldValue.serverTimestamp(), previousVersion: before.get("version") || 0 });
  });
  return { ok: true, action, id };
});
