# Progress

## Scope
Authentication, groups (create/join by code), tasks, shopping, and a shared group budget.

## Done
- Empty project runs on emulator.
- Added the Homi application specification in `docs/SPEC.md`.
- Phase 1 foundation: Firebase Auth and Firestore dependencies, Google Services plugin, app theme and palette, package structure, and `FirebaseManager`.
- Phase 2 authentication: registration, login, password reset, authenticated-session routing, and Firestore user profile creation.
- Phase 3 groups: create groups, join by invite code, live group/member lists, active-group session storage, and group switching.
- Phase 4 navigation and tasks: four-tab navigation, task creation by any group member, optional directed assignment, transactional eligibility-checked claiming, creator/admin reassignment of To Do tasks, claimer-only completion, filtering, and permanent completion history; tasks cannot be deleted.
- Phase 5 shared shopping: live To Buy and Purchased lists, add/edit/delete items, purchase tracking, clear-purchased action, and live Home counts.
- Phase 6 shared budget: integer-millime deposits and spending, permission-gated purchases, live balance and category summaries, permanent transaction history, and admin-managed spending permissions.
- Profile screen: authenticated user details, active-group switching, and a shared confirmed logout flow that removes Firestore listeners before signing out.
- Firestore rules cover user profiles, groups, tasks, shopping, and budget transactions; rules have not been deployed.
- Budget transactions cannot be updated or deleted. Firestore rules cannot calculate whether a purchase exceeds the current balance, so the repository checks the transaction history before accepting spending.
- `test` and `assembleDebug` pass. Phase 4 rules were loaded in the emulator; Phase 5 and Phase 6 rules have not been validated or deployed.

## Next
- Enable Email/Password in Firebase Authentication and review/deploy `firestore.rules` before live testing.
