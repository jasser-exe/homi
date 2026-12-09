# Homi

Homi is a native Android app for coordinating shared household tasks, shopping, and a group budget. Group members see changes in real time through Cloud Firestore.

## Features

- Email/password accounts and shared groups joined by invite code.
- Open or directed tasks, task history, and optional budget purchases.
- Shared shopping list with purchase tracking.
- Integer-millime budget deposits and spending, permission requests, and transaction history.
- Live Home dashboard and recent group activity.
- Group roles and Firestore rules for shared data access.

## Technology

- Java and Android XML layouts; minimum SDK 24.
- Material Components, Activities, Fragments, and RecyclerView.
- Firebase Authentication and Cloud Firestore.
- Repository pattern for Firebase access; money is stored as integer millimes.

## Open and run

1. Open the project root in Android Studio and allow Gradle sync to finish.
2. Connect a Firebase project as described below.
3. Select an emulator or connected Android device and run the `app` configuration.

From the project root, run the checks on Windows:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

## Firebase setup

1. Create a Firebase project and register an Android app with this project's application ID.
2. Download that project's `google-services.json` into the `app/` directory. Do not commit credentials for a different Firebase project.
3. In Firebase Console, enable **Authentication → Sign-in method → Email/Password**.
4. Create a Cloud Firestore database.
5. Publish the repository's `firestore.rules` using the Firebase Console or Firebase CLI. Review the rules for the project before publishing.
6. Sync Gradle and run the app.

## Test collaboration

Use two emulators, or one emulator and a phone, with separate registered accounts:

1. Account A creates a group and shares its invite code.
2. Account B joins using that code.
3. Create and claim a task or add a shopping item on one device; confirm it appears on the other.
4. As a member, request spending permission. As the admin, approve it and confirm the member can record an expense.
5. As the admin, add funds, then test a purchase task paid from the budget. The completed task and transaction should appear on both devices.

## Firestore data model

Group data is nested under `groups/{groupId}`; the user profiles, group indexes, and invite-code lookup are separate:

| Collection/document | Stored data |
|---|---|
| `users/{uid}` | Name, email, optional photo URL, creation time |
| `users/{uid}/groups/{groupId}` | Group name, role, invite code, and membership index |
| `groups/{groupId}` | Name, description, creator, invite code, currency, creation time |
| `groups/{groupId}/members/{uid}` | Display name, role, join time, and optional `canSpend` |
| `groups/{groupId}/tasks/{taskId}` | Task details, status, creator, optional assignee, claimer/completer, timestamps, and optional purchase/budget link |
| `groups/{groupId}/shoppingItems/{itemId}` | Product, quantity/unit, creator, purchase state, and timestamps |
| `groups/{groupId}/budgetTransactions/{transactionId}` | Deposit/spend type, title, integer millime amount, category, date, creator, and optional task ID |
| `groups/{groupId}/spendRequests/{uid}` | Requester, pending/decision status, decision maker, and timestamps |
| `groups/{groupId}/activity/{activityId}` | Actor, action type, short description, and server creation time |
| `inviteCodes/{code}` | Group ID and display name for joining by invite code |

Budget balance is derived from immutable transactions rather than stored separately. Older tasks without assignment fields are treated as open.

## Roles and permissions

| Action | Admin | Member |
|---|---:|---:|
| Read group data and create tasks/shopping items | Yes | Yes |
| Claim open tasks / complete tasks taken by self | Yes | Yes |
| Manage task assignees or task details | Yes | Creator, before completion |
| Add group funds | Yes | No |
| Spend from the group budget | Always | Only when `canSpend` is enabled |
| Approve/decline spending requests | Yes | No |
| Toggle a member's spending permission | Yes | No |

## Known limitations

- Firestore rules cannot calculate the current budget balance, so they cannot prove that a new expense is within available funds; the app checks this before writing.
- Rules cannot prove that a task completion and its budget transaction are a matching batch or that a task ID refers to the linked transaction.
- Activity history is best-effort: a failure to write an activity entry does not roll back the main action.
- Push notifications and offline conflict resolution beyond Firestore's default persistence are not implemented.
- Member removal and leaving a group are not exposed in the current UI.
