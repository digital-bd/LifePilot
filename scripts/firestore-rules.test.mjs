import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import { collection, doc, getDoc, getDocs, query, setDoc, where, deleteDoc, updateDoc, serverTimestamp } from "firebase/firestore";

const projectId = "demo-lifepilot";
const rulesSource = await readFile(new URL("../firestore.rules", import.meta.url), "utf8");
const indexConfig = JSON.parse(await readFile(new URL("../firestore.indexes.json", import.meta.url), "utf8"));
const indexFields = new Map(indexConfig.indexes.map(index => [index.collectionGroup, index.fields.map(field => field.fieldPath)]));
for (const collectionName of ["courses", "exams"]) assert.deepEqual(indexFields.get(collectionName), ["publicationStatus", "languageCode", "version"]);
for (const collectionName of ["subjects", "content_assets"]) assert.deepEqual(indexFields.get(collectionName), ["publicationStatus", "version"]);
const topicIndexes = indexConfig.indexes.filter(index => index.collectionGroup === "topics").map(index => index.fields.map(field => field.fieldPath));
assert(topicIndexes.some(fields => JSON.stringify(fields) === JSON.stringify(["publicationStatus", "languageCode", "version"])));
assert(topicIndexes.some(fields => JSON.stringify(fields) === JSON.stringify(["languageCode", "publicationStatus", "version"])));
assert.deepEqual(indexFields.get("lessons"), ["publicationStatus", "languageCode", "courseId", "version"]);
assert.deepEqual(indexFields.get("questions"), ["publicationStatus", "reviewStatus", "languageCode", "topicId", "version"]);

const adminEmail = "admin@example.com";
const rules = rulesSource.replace("muhitulislam384@gmail.com", adminEmail);
const testEnv = await initializeTestEnvironment({ projectId, firestore: { rules } });
const course = { title: "বাংলা ভিত্তি", level: "GENERAL", subject: "বাংলা", languageCode: "bn", publicationStatus: "PUBLISHED", contentOrigin: "DEMO", version: 1 };
const question = { topicId: "topic-a", sourceType: "EDITORIAL_PRACTICE", stem: "ভাষার কাজ কী?", options: ["যোগাযোগ", "ঘুম"], correctOptionIndex: 0, explanation: "যোগাযোগের মাধ্যম।", reviewStatus: "APPROVED", difficulty: 1, languageCode: "bn", publicationStatus: "PUBLISHED", contentOrigin: "DEMO", version: 1 };

try {
  await testEnv.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await setDoc(doc(db, "courses", "published"), course);
    await setDoc(doc(db, "courses", "draft"), { ...course, publicationStatus: "DRAFT" });
    await setDoc(doc(db, "questions", "approved"), question);
    await setDoc(doc(db, "questions", "unreviewed"), { ...question, reviewStatus: "NEEDS_REVIEW" });
    await setDoc(doc(db, "users", "user-a", "notes", "note-a"), { body: "private" });
  });

  const publicDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(publicDb, "courses", "published")));
  await assertFails(getDoc(doc(publicDb, "courses", "draft")));
  await assertSucceeds(getDoc(doc(publicDb, "questions", "approved")));
  await assertFails(getDoc(doc(publicDb, "questions", "unreviewed")));
  await assertFails(setDoc(doc(publicDb, "courses", "attacker"), course));
  await assertSucceeds(getDocs(query(collection(publicDb, "courses"), where("publicationStatus", "==", "PUBLISHED"))));
  await assertFails(getDocs(collection(publicDb, "courses")));
  await assertFails(getDoc(doc(publicDb, "admin_audit_logs", "missing")));

  const ownerDb = testEnv.authenticatedContext("user-a", { email_verified: true, email: "user@example.com" }).firestore();
  const otherDb = testEnv.authenticatedContext("user-b", { email_verified: true, email: "other@example.com" }).firestore();
  await assertSucceeds(getDoc(doc(ownerDb, "users", "user-a", "notes", "note-a")));
  await assertFails(getDoc(doc(otherDb, "users", "user-a", "notes", "note-a")));
  await assertFails(setDoc(doc(ownerDb, "questions", "client-write"), question));

  const adminDb = testEnv.authenticatedContext("admin-1", { email_verified: true, email: adminEmail }).firestore();
  await assertSucceeds(setDoc(doc(adminDb, "courses", "admin-created"), course));
  await assertSucceeds(updateDoc(doc(adminDb, "courses", "admin-created"), { publicationStatus: "ARCHIVED" }));
  await assertSucceeds(deleteDoc(doc(adminDb, "courses", "admin-created")));
  await assertSucceeds(setDoc(doc(adminDb, "admin_audit_logs", "admin-log"), {
    actorUid: "admin-1", actorEmail: adminEmail, action: "CREATE", collection: "courses",
    documentId: "admin-created", timestamp: serverTimestamp()
  }));
  await assertFails(updateDoc(doc(adminDb, "admin_audit_logs", "admin-log"), { action: "DELETE" }));

  const unverifiedAdminDb = testEnv.authenticatedContext("admin-2", { email_verified: false, email: adminEmail }).firestore();
  const wrongEmailDb = testEnv.authenticatedContext("admin-3", { email_verified: true, email: "attacker@example.com" }).firestore();
  await assertFails(setDoc(doc(unverifiedAdminDb, "courses", "blocked"), course));
  await assertFails(setDoc(doc(wrongEmailDb, "courses", "blocked"), course));

  await assertFails(setDoc(doc(adminDb, "questions", "bad-demo-past-paper"), {
    ...question, sourceType: "VERIFIED_PAST_QUESTION"
  }));
  await assertFails(setDoc(doc(adminDb, "questions", "bad-published-unreviewed"), {
    ...question, reviewStatus: "NEEDS_REVIEW"
  }));
  await assertSucceeds(setDoc(doc(adminDb, "questions", "good-question"), question));

  console.log("Firestore Spark-plan rules, admin allowlist, audit, question validation and index tests passed.");
} finally {
  await testEnv.cleanup();
}
