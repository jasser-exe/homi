# Progress

## Scope
Authentication, groups (create/join by code), tasks, shopping, and equal-split expenses.

## Done
- Empty project runs on emulator.
- Added the Homi application specification in `docs/SPEC.md`.
- Phase 1 foundation: Firebase Auth and Firestore dependencies, Google Services plugin, app theme and palette, package structure, and `FirebaseManager`.
- Phase 2 authentication: registration, login, password reset, authenticated-session routing, and Firestore user profile creation.
- Phase 3 groups: create groups, join by invite code, live group/member lists, active-group session storage, and group switching.
- Phase 4 navigation and tasks: four-tab navigation, home group summary, task creation and editing, assignment, filtering, live task updates, and task deletion.
- Shopping and expenses tabs currently show placeholders.
- Added Firestore rules for user profiles, group membership, invite codes, and tasks; rules have not been deployed.
- `assembleDebug` succeeded after Phase 4, and the Firestore emulator loaded the rules.

## Next
- Implement shopping and equal-split expenses.
- Enable Email/Password in Firebase Authentication and review/deploy `firestore.rules` before live testing.
