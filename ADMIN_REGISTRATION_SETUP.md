# FlowQ Admin Registration Setup

## Why the previous Admin registration failed

The previous Realtime Database rules only allowed an Admin role when an Admin record already existed for the same UID. During first registration, that record did not exist yet, so profile creation was rejected. This is a circular setup requirement.

## One-time setup in Firebase

1. Open Firebase Console and select project `queue-73708`.
2. Open Realtime Database and confirm the database URL is:
   `https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app`.
3. In the Realtime Database Data tab, create an `AdminCodes` node.
4. Add one invite code per authorized administrator. The key must exactly match the Admin Invite Code entered in the app. Use a random 24–64 character alphanumeric value (not a short numeric PIN).

Example structure (replace the example code with a private code you generate):

```json
{
  "AdminCodes": {
    "A7kP9mQ2xR8vN4cT6bW1zH5jL3sD0fG9": {
      "active": true
    }
  }
}
```

Do not use the example token in a real deployment. Generate a unique, random 24–64 character alphanumeric token and share it only with the intended administrator. The app accepts 24–64 alphanumeric characters.

5. Open Realtime Database > Rules and publish the contents of `database.rules.json` from this repository.
6. Test with a fresh Admin Number that has not previously been claimed.

## Registration sequence

- Customer: Firebase Authentication account is created, then `Users/{uid}` is saved with role `Customer`.
- Admin: the app atomically claims `AdminCodes/{adminNumber}` for the signed-in UID, writes `Users/{uid}` with role `Admin`, and then writes `Admin/{uid}/active = true`.
- A claimed code cannot be claimed by a different UID.
- If an email/password account was created but its profile write failed, retrying registration with the same email and password signs into that existing Firebase account and retries profile creation. If a profile already exists, the app asks the user to log in instead.

## Important deployment security note

This client-side invite-code flow is suitable as a controlled project/demo allowlist, not as the strongest production-grade administrator provisioning design. Realtime Database transactions require the client to read the invite record, so a short numeric code is susceptible to guessing by an authenticated attacker. For production, move code verification and Admin activation to a trusted Cloud Function or backend, use high-entropy single-use secrets, and apply server-side rate limiting. Never let an untrusted client write its own Admin role or activation flag without trusted verification.

## Existing database accounts

If Firebase Authentication already contains an account but `Users/{uid}` is missing, use the same email/password in Register again to trigger the recovery path, or sign in through the app's recovery workflow. For an Admin, the invite code must still be active and unclaimed (or already claimed by that same UID).
