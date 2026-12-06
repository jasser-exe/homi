# Homi — Complete Android Application Development Specification

## 1. Project Overview

**Application name:** Homi (معاك)  
**Tagline:** Everything shared. Everything organized.  
**Platform:** Android  
**Development environment:** Android Studio  
**Programming language:** Java  
**UI technology:** XML  
**Backend:** Firebase  
**Authentication:** Firebase Authentication  
**Database:** Cloud Firestore  
**UI framework:** Material Design 3  
**Architecture:** Modular, repository-based Android architecture  
**Target audience:** Individuals, roommates, families, couples, friends and student groups.

### Product Description

Homi is a collaborative shared-life management Android application designed to help people coordinate everyday responsibilities, organize shared shopping lists and manage common expenses.

People who live together or share responsibilities often rely on scattered WhatsApp conversations, handwritten notes and manual calculations. This creates confusion about who is responsible for a task, what needs to be purchased and who owes money.

Homi solves this problem by providing a centralized digital space where multiple users can collaborate through their own Android devices.

Users can create groups, invite other people, assign tasks, update shared shopping lists and record expenses. Every group member receives updated information through real-time synchronization.

The application should feel like a polished, modern commercial product rather than a basic university CRUD project.

---

# 2. Main Product Principles

The application must follow these principles:

1. Simplicity: Users should understand the interface without tutorials.
2. Collaboration: Multiple people must be able to work in the same group.
3. Synchronization: Changes should appear on other members' devices automatically.
4. Clarity: Financial information and task responsibilities must be easy to understand.
5. Reliability: Invalid inputs, network failures and unexpected situations must be handled properly.
6. Privacy: Users must only access information belonging to groups they are authorized to access.
7. Consistency: Every screen must follow the same visual design system.

The application must support multiple groups per user.

Examples:
- Apartment 204
- Family
- University Project
- Weekend Trip

Each group must have completely independent tasks, shopping items and expenses.

---

# 3. Technology Stack and Restrictions

Use the following technologies:

| Component | Technology |
|---|---|
| IDE | Android Studio |
| Language | Java |
| Interface | Android XML layouts |
| Minimum SDK | API 24 or higher |
| Database | Cloud Firestore |
| Authentication | Firebase Authentication |
| UI Components | Material Components for Android |
| Lists | RecyclerView |
| Navigation | Activities and Fragments |
| Image Loading | Optional Glide |
| Architecture | Repository pattern |
| Build system | Gradle |
| Version control | Git |

### Strict development requirements

- Build a native Android application.
- Use Java, not Kotlin.
- Use XML layouts, not Jetpack Compose.
- Do not use React Native, Flutter, Expo or web technologies.
- Do not implement the application as a website inside a WebView.
- Use Android Studio-compatible project structure.
- Use Firebase for shared multi-user data.
- Do not use SQLite as the primary shared database.
- Avoid unnecessary external libraries.
- Use current stable and mutually compatible Android and Firebase dependencies.
- Keep dependencies centralized where appropriate.
- Do not hardcode credentials, API keys beyond normal Firebase configuration, or sensitive secrets.

The project must be buildable and executable through Android Studio.

---

# 4. Application Navigation

The application consists of three main stages.

### Stage A: Authentication

- Splash Screen
- Onboarding
- Login
- Registration
- Forgot Password

### Stage B: Group Management

- Group Selection
- Create Group
- Join Group
- Group Invitation

### Stage C: Main Application

Use a bottom navigation bar with four primary sections:

1. Home
2. Tasks
3. Shopping
4. Expenses

The application should also provide access to:
- Group Members
- Group Settings
- User Profile
- Notifications

The selected group must remain active while navigating between the main sections.

If the user belongs to multiple groups, provide a group switcher in the application header.

---

# 5. Authentication System

Implement authentication using Firebase Authentication.

### Registration

Required fields:
- Full name
- Email
- Password
- Confirm password

Requirements:
- Validate all fields.
- Check email format.
- Require a reasonable password length.
- Confirm that passwords match.
- Display understandable validation errors.
- Prevent duplicate registration.
- Save the user's profile in Firestore.
- Navigate to group selection after successful registration.

### Login

Fields:
- Email
- Password

Features:
- Email/password authentication.
- Password visibility toggle.
- Forgot password.
- Remember authenticated session.
- Display incorrect credentials errors.
- Loading indicator during authentication.

### Logout

Allow users to log out from their profile or settings.

After logout, return to the login screen.

---

# 6. Group Management System

Groups are the foundation of Homi.

A user can create multiple groups and join multiple existing groups.

### Create Group

Required fields:
- Group name
- Optional description

Upon creation:
- Generate a unique invitation code.
- Set the creator as group administrator.
- Add the creator to the group members.
- Save the group in Firestore.
- Navigate to the group dashboard.

### Join Group

Provide an input field for an invitation code.

Requirements:
- Validate the code.
- Check that the group exists.
- Prevent duplicate membership.
- Add the user to the group.
- Display a confirmation.
- Navigate to the group dashboard.

### Group Members

Display:
- Member name
- Profile picture or initials
- Membership role
- Join date

Roles:
- Admin
- Member

Administrator permissions:
- Edit group information.
- Generate or revoke invitation codes.
- Remove members.
- Delete the group.

Member permissions:
- View group information.
- Create and manage shared tasks.
- Manage shopping items.
- Record expenses.
- View group members.

All permissions must be enforced through Firestore Security Rules, not just by hiding buttons in the interface.

---

# 7. Module One: Shared Tasks

## Purpose

Allow group members to create, assign and monitor everyday responsibilities.

### Task List Screen

Display all tasks belonging to the active group.

Each task card should contain:
- Task title
- Assigned member
- Due date
- Priority
- Status

Provide filters:
- All
- To Do
- In Progress
- Completed

Additional filters:
- Assigned to me
- Assigned to a specific member
- Priority

### Create Task Screen

Fields:

1. Task title (required).
2. Description (optional).
3. Assigned member (required).
4. Due date (optional).
5. Priority (Low, Medium, High).

Automatically record:
- Creator ID
- Creation timestamp
- Initial status

Initial status: To Do.

### Task Details Screen

Display all task information.

Actions:
- Edit task.
- Change assigned member.
- Change priority.
- Change status.
- Delete task.

Status values:
- TODO
- IN_PROGRESS
- COMPLETED

### Task Business Rules

- Every task must belong to one group.
- Every task must have a creator.
- Every task must have an assigned member.
- Assigned members must belong to the same group.
- Every group member can see group tasks.
- Updates must synchronize automatically.
- Invalid or empty titles must be rejected.
- Completed tasks must remain accessible in task history.

---

# 8. Module Two: Shared Shopping Lists

## Purpose

Allow all group members to maintain and update a common shopping list.

### Shopping Screen

Organize the screen into two sections:

**To Buy**
- Products not yet purchased.

**Purchased**
- Products already purchased.

Each shopping item should display:
- Product name
- Quantity
- Unit
- Added by
- Purchase status

### Add Shopping Item

Fields:
- Product name
- Quantity
- Unit

Supported units:
- Piece
- Kilogram
- Gram
- Liter
- Milliliter
- Package
- Other

### Shopping Actions

- Add product.
- Edit product.
- Delete product.
- Mark as purchased.
- Mark as not purchased.
- View who added an item.
- View who purchased an item.
- Clear purchased items with confirmation.

### Shopping Business Rules

- All members see the same shopping list.
- Adding an item updates the list for everyone.
- Purchasing an item changes its status for everyone.
- The application must record who purchased the item.
- Empty product names are not allowed.
- Quantity must be positive.
- Purchased items should remain available until explicitly deleted or archived.

Do not automatically delete purchased products.

---

# 9. Module Three: Shared Expenses

## Purpose

Allow group members to record shared spending and calculate who owes money.

This module is particularly important and must be implemented carefully.

### Expenses Dashboard

Display:

- Total group expenses.
- Amount paid by the current user.
- Amount owed by the current user.
- Amount owed to the current user.

Provide an expense history list.

Each transaction should display:
- Description
- Amount
- Category
- Person who paid
- Date

### Add Expense Screen

Fields:

1. Description.
2. Amount.
3. Category.
4. Paid by.
5. Participating members.
6. Date.

Expense categories:
- Groceries
- Bills
- Transport
- Rent
- Household
- Entertainment
- Other

The current user should be selected as the default payer, but this must be editable.

### Expense Splitting

Version 1 must support equal splitting between selected participants.

Example:

Jasser pays 90 TND.

Participants:
- Jasser
- Ahmed
- Sarah

Each person's share:

90 / 3 = 30 TND.

Result:

| Member | Paid | Share | Balance |
|---|---:|---:|---:|
| Jasser | 90 | 30 | +60 |
| Ahmed | 0 | 30 | -30 |
| Sarah | 0 | 30 | -30 |

Positive balance means the member should receive money.

Negative balance means the member owes money.

### Financial Calculation Requirements

- Use integer millimes for monetary storage.
- Never rely on floating-point arithmetic for financial calculations.
- Store expense amount in integer millimes.
- Calculate each participant's share.
- Handle division remainders deterministically.
- Ensure the sum of all shares equals the original expense.
- Exclude non-participating group members.
- Calculate balances from recorded transactions and settlements.

### Expense Details

Display:
- Description
- Total amount
- Payer
- Participants
- Individual shares
- Date
- Category

Actions:
- Delete expense with confirmation.
- View transaction details.

Deleting an expense must reverse its financial impact for every participant.

### Settlements

Implement a basic settlement feature.

Example:

Ahmed owes Jasser 30 TND.

Ahmed records that he has paid Jasser.

The application records the settlement and recalculates their balances.

Settlement records must not be confused with new expenses.

For the initial version, settlements can be manually recorded and confirmed by the involved members. Do not implement real bank payments.

---

# 10. Home Dashboard

The dashboard should provide an overview of the currently selected group.

### Header

Display:
- Homi logo.
- Current group name.
- Group switcher.
- Notification icon.
- User profile access.

### Dashboard Components

**Task Summary**
- Pending tasks.
- Tasks due today.
- Completed tasks.

**Shopping Summary**
- Number of products to buy.
- Number of purchased products.

**Expense Summary**
- Current user's balance.
- Total group spending.
- Recent expenses.

**Upcoming Tasks**
Display the next few tasks with their deadlines and assigned members.

**Recent Activity**
Display recent actions such as:
- Ahmed added a shopping item.
- Sarah completed a task.
- Jasser recorded an expense.

The dashboard should update automatically when group information changes.

Do not overload the dashboard with unnecessary charts.

---

# 11. Notifications

Version 1 should include basic in-app notification functionality if time permits.

Examples:
- Someone assigned you a task.
- A task was completed.
- A new shopping item was added.
- A new expense was recorded.
- Someone recorded a settlement.

Use Firestore-based notification records.

Push notifications through Firebase Cloud Messaging can be implemented as a later enhancement.

---

# 12. Database Architecture

Use Cloud Firestore.

Recommended structure:

```text
users/
  {uid}/
    name
    email
    photoUrl
    createdAt

groups/
  {groupId}/
    name
    description
    createdBy
    inviteCode
    currency
    createdAt

    members/
      {uid}/
        displayName
        role
        joinedAt

    tasks/
      {taskId}/
        title
        description
        assignedTo
        createdBy
        priority
        status
        dueDate
        createdAt
        updatedAt

    shoppingItems/
      {itemId}/
        name
        quantity
        unit
        addedBy
        purchasedBy
        isPurchased
        createdAt
        updatedAt

    expenses/
      {expenseId}/
        title
        amountInMillimes
        category
        paidBy
        participants
        shares
        createdAt
        createdBy

    settlements/
      {settlementId}/
        fromUser
        toUser
        amountInMillimes
        status
        createdAt
        confirmedAt

    activity/
      {activityId}/
        actorId
        actionType
        description
        createdAt
```

Use Firestore server timestamps wherever appropriate.

Use stable IDs instead of names as foreign references.

Do not store duplicated financial balances as the only source of truth. Balances must be calculated from expenses and confirmed settlements.

For efficient user group discovery, maintain a user's group references or membership index in a suitable Firestore structure.

---

# 13. Firestore Security

Security is mandatory.

Implement Firestore Security Rules that enforce:

1. Authenticated users only.
2. Users can read only groups they belong to.
3. Users cannot access another group's private data.
4. Only group members can read group tasks.
5. Only group members can create group shopping items.
6. Only authorized members can modify group records.
7. Only administrators can perform administrator operations.
8. Users cannot impersonate other members by changing creator or payer IDs.
9. Settlement records must be validated.
10. Users cannot arbitrarily modify another user's profile.

Validate incoming data types and required fields.

Do not rely solely on client-side checks.

Never use open development rules in the final project.

---

# 14. UI and Visual Identity

## Design Philosophy

Homi must have a minimal, modern, friendly and premium interface.

Visual inspiration:
- Modern productivity applications.
- Minimal finance applications.
- Clean household management applications.

The interface must be uncluttered, with generous spacing, consistent typography and subtle visual hierarchy.

Avoid:
- Excessive gradients.
- Unnecessary animations.
- Too many colors.
- Crowded screens.
- Excessive rounded cards.
- Generic default Android styling.
- Emoji replacing important interface icons.

## Color Palette

Primary green:
#557B68

Background:
#F8F9F7

Surface:
#FFFFFF

Primary text:
#202923

Secondary text:
#87918A

Border:
#E7EBE7

Success:
#3F805C

Warning:
#D69B42

Error:
#C75C5C

Use these colors consistently.

## Typography

Use Roboto or a suitable modern sans-serif typeface.

Typography hierarchy:
- Screen titles: 24sp.
- Section titles: 18sp.
- Card titles: 16sp.
- Body text: 14sp.
- Secondary information: 12sp.

Use appropriate font weights rather than making everything bold.

## Components

Implement reusable components:

- Primary buttons.
- Secondary buttons.
- Text fields.
- Task cards.
- Shopping item rows.
- Expense cards.
- Member avatars.
- Status indicators.
- Priority indicators.
- Empty states.
- Loading indicators.
- Confirmation dialogs.
- Bottom navigation.

Use Material Design components where appropriate.

## Layout Requirements

- Use responsive XML layouts.
- Support different Android screen sizes.
- Avoid fixed absolute positioning.
- Use proper margins and padding.
- Respect system insets.
- Ensure readable contrast.
- Support keyboard visibility without hiding form buttons.
- Provide scrolling for long content.

---

# 15. Android Project Architecture

Use a clean and understandable Java package structure.

Recommended:

```text
com.homi.app
│
├── data
│   ├── models
│   │   ├── User.java
│   │   ├── Group.java
│   │   ├── GroupMember.java
│   │   ├── Task.java
│   │   ├── ShoppingItem.java
│   │   ├── Expense.java
│   │   ├── ExpenseShare.java
│   │   └── Settlement.java
│   │
│   ├── repositories
│   │   ├── AuthRepository.java
│   │   ├── GroupRepository.java
│   │   ├── TaskRepository.java
│   │   ├── ShoppingRepository.java
│   │   └── ExpenseRepository.java
│   │
│   └── firebase
│       └── FirebaseManager.java
│
├── ui
│   ├── auth
│   ├── groups
│   ├── home
│   ├── tasks
│   ├── shopping
│   ├── expenses
│   ├── members
│   └── profile
│
├── adapters
│   ├── TaskAdapter.java
│   ├── ShoppingAdapter.java
│   ├── ExpenseAdapter.java
│   └── MemberAdapter.java
│
├── utils
│   ├── ValidationUtils.java
│   ├── DateUtils.java
│   ├── CurrencyUtils.java
│   └── Constants.java
│
└── HomiApplication.java
```

This is a suggested organization. Adjust it when necessary, but maintain separation between interface code, data access and business logic.

Avoid putting all application logic inside Activity classes.

---

# 16. Required XML Layouts

Create separate XML files for every major screen.

Suggested layout files:

```text
activity_splash.xml
activity_login.xml
activity_register.xml
activity_forgot_password.xml

activity_group_selection.xml
activity_create_group.xml
activity_join_group.xml

activity_main.xml
fragment_home.xml
fragment_tasks.xml
fragment_shopping.xml
fragment_expenses.xml

activity_create_task.xml
activity_task_details.xml

activity_add_shopping_item.xml

activity_add_expense.xml
activity_expense_details.xml
activity_settlement.xml

activity_members.xml
activity_profile.xml
activity_group_settings.xml

item_task.xml
item_shopping.xml
item_expense.xml
item_member.xml
item_activity.xml
```

Also create:
- Color resources.
- String resources.
- Dimension resources.
- Drawable resources.
- Theme resources.
- Vector icons.

Do not put all screen layouts into one enormous XML file.

---

# 17. Error Handling and Validation

The application must handle:

- Empty required fields.
- Invalid email addresses.
- Weak passwords.
- Incorrect invitation codes.
- Duplicate group membership.
- Missing group information.
- Invalid task deadlines.
- Invalid quantities.
- Negative or zero expense amounts.
- Empty expense participant lists.
- Network disconnection.
- Firebase authentication failures.
- Firestore permission errors.
- Unexpected database errors.

Display friendly messages rather than technical Firebase exceptions.

All asynchronous operations must have proper loading and error states.

Prevent duplicate submissions when the user taps a button multiple times.

Provide confirmation before destructive actions.

---

# 18. Development Workflow

Develop the application in small, verifiable stages.

Do not generate the entire application in one uncontrolled code-generation step.

### Phase 1: Foundation

1. Create the Android Studio project.
2. Configure Java and XML.
3. Configure Gradle dependencies.
4. Connect Firebase.
5. Create the package structure.
6. Implement the theme and reusable components.
7. Verify that the application builds.

### Phase 2: Authentication

1. Login.
2. Registration.
3. Forgot password.
4. User profile.
5. Session management.

Test using Firebase Authentication.

### Phase 3: Groups

1. Create group.
2. Generate invitation code.
3. Join group.
4. Display members.
5. Group switching.

Test using two separate accounts.

### Phase 4: Tasks

1. Task creation.
2. Task assignment.
3. Task listing.
4. Status updates.
5. Editing and deletion.
6. Filtering.

### Phase 5: Shopping

1. Add products.
2. Display products.
3. Edit and delete products.
4. Mark purchased.
5. Synchronize changes.

### Phase 6: Expenses

1. Add expense.
2. Select payer.
3. Select participants.
4. Calculate equal shares.
5. Display balances.
6. Record settlements.
7. Test financial calculations.

### Phase 7: Integration and Polish

1. Complete dashboard.
2. Add activity feed.
3. Add loading and empty states.
4. Improve error handling.
5. Test security rules.
6. Test different screen sizes.
7. Test synchronization.
8. Prepare demonstration scenarios.

---

# 19. Testing Requirements

Test the application using at least two independent accounts.

Example:

Account 1: Jasser  
Account 2: Ahmed

Create a group called Apartment 204.

Testing scenarios:

### Authentication
- Register both users.
- Log in and log out.
- Verify persistent sessions.

### Groups
- Jasser creates Apartment 204.
- Ahmed joins using the invitation code.
- Both users can access the group.
- An unrelated account cannot access it.

### Tasks
- Jasser creates a task.
- Jasser assigns it to Ahmed.
- Ahmed sees the task.
- Ahmed marks it completed.
- Jasser sees the updated status.

### Shopping
- Ahmed adds milk.
- Jasser sees milk.
- Jasser marks it purchased.
- Ahmed sees the updated state.

### Expenses
- Jasser records a 60 TND expense.
- Jasser and Ahmed participate.
- Each person's share is 30 TND.
- Jasser has a positive balance of 30 TND.
- Ahmed has a negative balance of 30 TND.
- Ahmed records a settlement.
- Both accounts display the correct updated balances.

### Security
- Try accessing another group's information.
- Try modifying data without authorization.
- Verify that Firestore rejects unauthorized operations.

### Network
- Test offline reads where cached data is available.
- Test writes during temporary disconnection.
- Verify synchronization after reconnection.
- Display appropriate errors if an operation cannot be completed.

---

# 20. Project Quality Requirements

The finished application must:

- Compile successfully.
- Launch without crashing.
- Use real Firebase functionality.
- Have functional navigation.
- Use persistent database records.
- Support multiple accounts.
- Support multiple groups per account.
- Synchronize shared data.
- Have complete CRUD operations for the three modules.
- Have accurate financial calculations.
- Have appropriate validation.
- Have secure database access.
- Use consistent XML styling.
- Contain readable and documented Java code.

Do not create fake functionality.

Do not use hardcoded example users or static dashboard numbers in the finished application.

Do not replace Firebase operations with temporary local arrays.

Do not leave major buttons without actions.

Do not claim that synchronization or persistence works unless it has been implemented and tested.

If Firebase configuration is missing, explain the exact setup required and provide a working integration point rather than pretending that authentication or synchronization is functional.

---

# 21. Expected Deliverables

The final result must include:

1. A complete Android Studio project.
2. Java source files.
3. XML layout files.
4. Drawable and vector resources.
5. Firebase integration.
6. Firestore data model.
7. Firestore Security Rules.
8. Gradle configuration.
9. README.md with setup instructions.
10. Testing instructions.
11. Screenshots of the main application screens.

The README must explain:
- How to open the project in Android Studio.
- How to connect a Firebase project.
- Where to place google-services.json.
- How to enable Email/Password authentication.
- How to create Firestore.
- How to deploy Firestore Security Rules.
- How to run the application.
- How to test collaboration using two accounts.

---

# 22. Instructions to the AI Development Agent

You are acting as a senior Android developer and software architect.

Your responsibility is to build Homi as a complete, functional native Android application.

Before implementation:

1. Inspect the existing project directory.
2. Determine whether an Android Studio project already exists.
3. Review the Gradle and Android configuration.
4. Identify missing Firebase configuration.
5. Propose the implementation plan.

During implementation:

- Work incrementally.
- Generate complete files, not disconnected snippets.
- Use Java and XML exclusively for Android application development.
- Maintain a consistent architecture.
- Reuse components.
- Avoid duplicated code.
- Explain important implementation decisions.
- Keep the project buildable after each development phase.
- Run Gradle builds and fix compilation errors.
- Do not silently remove existing functionality.
- Do not overwrite existing user work without checking it.
- Never invent Firebase configuration or credentials.

If a feature cannot be completed because credentials, external configuration or user input are missing, explain exactly what is required.

After each major phase:

1. List the files created or modified.
2. Explain the functionality implemented.
3. Report build and test results.
4. Identify remaining issues.
5. Provide the next implementation steps.

**Start by preparing the Android Studio project foundation and Firebase integration. Do not attempt to implement all modules at once.**

The ultimate goal is a polished, reliable, genuinely collaborative Android application that can be demonstrated successfully on two separate Android devices.
