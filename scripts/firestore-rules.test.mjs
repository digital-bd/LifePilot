import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment
} from "@firebase/rules-unit-testing";
import {
  collection,
  doc,
  getDoc,
  getDocs,
  query,
  setDoc,
  where
} from "firebase/firestore";

const projectId = "demo-lifepilot";
const rules = await readFile(new URL("../firestore.rules", import.meta.url), "utf8");
const indexConfig = JSON.parse(await readFile(new URL("../firestore.indexes.json", import.meta.url), "utf8"));
const indexFields = new Map(indexConfig.indexes.map(index => [
  index.collectionGroup,
  index.fields.map(field => field.fieldPath)
]));
for (const collectionName of ["courses", "exams"]) {
  assert.deepEqual(indexFields.get(collectionName), ["publicationStatus", "languageCode", "version"]);
}
for (const collectionName of ["subjects", "content_assets"]) {
  assert.deepEqual(indexFields.get(collectionName), ["publicationStatus", "version"]);
}
assert.deepEqual(indexFields.get("topics"), ["publicationStatus", "languageCode", "version"]);
assert.deepEqual(indexFields.get("lessons"), ["publicationStatus", "languageCode", "courseId", "version"]);
assert.deepEqual(indexFields.get("questions"), ["publicationStatus", "reviewStatus", "languageCode", "topicId", "version"]);
const testEnv = await initializeTestEnvironment({ projectId, firestore: { rules } });

try {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "courses", "published"), { title: "Published", publicationStatus: "PUBLISHED" });
    await setDoc(doc(db, "courses", "draft"), { title: "Draft", publicationStatus: "DRAFT" });
    await setDoc(doc(db, "questions", "approved"), {
      stem: "Approved question",
      publicationStatus: "PUBLISHED",
      reviewStatus: "PUBLISHED"
    });
    await setDoc(doc(db, "questions", "unreviewed"), {
      stem: "Unreviewed question",
      publicationStatus: "PUBLISHED",
      reviewStatus: "NEEDS_REVIEW"
    });
    await setDoc(doc(db, "users", "user-a", "notes", "note-a"), { body: "private" });
  });

  const publicDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(publicDb, "courses", "published")));
  await assertFails(getDoc(doc(publicDb, "courses", "draft")));
  await assertSucceeds(getDoc(doc(publicDb, "questions", "approved")));
  await assertFails(getDoc(doc(publicDb, "questions", "unreviewed")));
  await assertFails(setDoc(doc(publicDb, "courses", "attacker"), {
    title: "Injected",
    publicationStatus: "PUBLISHED"
  }));
  await assertSucceeds(getDocs(query(
    collection(publicDb, "courses"),
    where("publicationStatus", "==", "PUBLISHED")
  )));
  await assertFails(getDocs(collection(publicDb, "courses")));

  const ownerDb = testEnv.authenticatedContext("user-a", { email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext("user-b", { email_verified: true }).firestore();
  await assertSucceeds(getDoc(doc(ownerDb, "users", "user-a", "notes", "note-a")));
  await assertFails(getDoc(doc(otherDb, "users", "user-a", "notes", "note-a")));
  await assertFails(setDoc(doc(ownerDb, "questions", "client-write"), {
    stem: "Client write",
    publicationStatus: "PUBLISHED",
    reviewStatus: "PUBLISHED"
  }));

  console.log("Firestore security rules and catalogue index tests passed.");
} finally {
  await testEnv.cleanup();
}
