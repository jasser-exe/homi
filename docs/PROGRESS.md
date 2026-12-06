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
- Phase 5 shared shopping: live To Buy and Purchased lists, add/edit/delete items, purchase tracking, clear-purchased action, and live Home counts.
- Added Firestore rules for user profiles, group membership, invite codes, tasks, and shopping items; rules have not been deployed.
- `assembleDebug` succeeded after Phase 5. Phase 4 rules were loaded in the emulator; Phase 5 rules have not been validated or deployed.
- Expenses tab still shows a placeholder.

## Next
- Implement equal-split expenses.
- Enable Email/Password in Firebase Authentication and review/deploy `firestore.rules` before live testing.
