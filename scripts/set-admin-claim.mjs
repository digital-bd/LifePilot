import { initializeApp, applicationDefault } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";

const uid = process.argv[2];
if (!uid) {
  console.error("Usage: GOOGLE_APPLICATION_CREDENTIALS=<secure-service-account.json> node scripts/set-admin-claim.mjs <firebase-auth-uid>");
  process.exit(1);
}
initializeApp({ credential: applicationDefault() });
const user = await getAuth().getUser(uid);
await getAuth().setCustomUserClaims(uid, { ...(user.customClaims || {}), admin: true });
console.log("Admin claim assigned to UID:", uid);
console.log("The user must sign out and sign in again to refresh the ID token.");
