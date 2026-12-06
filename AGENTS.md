# Homi: agent rules

Homi is a native Android app (Java + XML) for shared tasks, shopping lists
and expenses in groups. Backend: Firebase Auth + Cloud Firestore.

## Hard rules
- Java only (no Kotlin), XML layouts only (no Compose)
- Package: com.homi.app, min SDK 24
- Material Components, RecyclerView, Activities + Fragments
- Repository pattern: no Firestore calls inside Activities/Fragments
- Money is stored as integer millimes, never float or double
- No fake data, no local arrays replacing Firebase
- Never invent Firebase credentials; google-services.json is added by me
- Validate inputs and show friendly error messages (no raw exceptions)
- Disable buttons during async work to prevent double submits

## Workflow
- Work one step at a time, only what I ask
- Complete files, not snippets
- After each step: run .\gradlew.bat assembleDebug, fix errors, then list
  files changed and what to test
- Update docs/PROGRESS.md after each step
- Keep code simple and commented so I can explain it in an oral check

## Colors
Primary #557B68, background #F8F9F7, surface #FFFFFF, text #202923,
secondary text #87918A, border #E7EBE7, success #3F805C,
warning #D69B42, error #C75C5C

## Scope (demo on Dec 9)
Auth, groups (create/join by invite code), tasks, shopping,
expenses (equal split). Full spec: docs/SPEC.md
