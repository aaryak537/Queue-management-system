# 🚦 FlowQ — Smart Queue Management System

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Java-orange?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java" />
  <img src="https://img.shields.io/badge/UI-XML%20%7C%20Material%20Design-6750A4?style=for-the-badge&logo=materialdesign&logoColor=white" alt="XML and Material Design" />
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/Database-Realtime%20Database-FFA000?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase Realtime Database" />
  <img src="https://img.shields.io/badge/Min%20SDK-26-success?style=for-the-badge" alt="Minimum SDK 26" />
</p>

<p align="center">
  <strong>Skip the Wait. FlowSmarter.</strong><br />
  A mobile-first digital queue management system for customers and service administrators.
</p>

---

## 📌 About FlowQ

**FlowQ** is an Android-based smart queue management application that helps customers join service queues digitally and follow their token status without waiting in a crowded physical line.

The application provides separate experiences for **Customers** and **Administrators**. Customers can discover available queues, join a queue, view their tokens, follow queue progress, receive in-app updates and explore participating shops and promotions. Administrators can manage queues and tokens, monitor activity and maintain shop and promotion information.

FlowQ is designed for practical service environments such as clinics, hospitals, local service centres, shops and other places where people regularly wait for assistance.

> **The goal:** make waiting more predictable for customers and queue operations easier for service providers.

## ❗ The Problem

| Challenge | Impact |
|---|---|
| Physical waiting lines | Customers spend time standing in crowded areas. |
| Limited queue visibility | People may not know how many customers are ahead. |
| Manual token handling | Staff need to manage and communicate queue changes manually. |
| Uncertain waiting time | Customers find it difficult to plan their time. |
| Disconnected service information | Customers may not know about nearby participating shops or offers. |

## 💡 The FlowQ Solution

FlowQ brings queue access and queue administration into one Android application.

- Customers can find an available queue and request a digital token.
- Token and queue information is stored in Firebase Realtime Database.
- Firebase listeners allow connected screens to respond to database changes.
- Administrators can manage the queue and update token status.
- Customer-facing screens can reflect token and service updates.
- Shops and promotions provide a foundation for connecting local businesses with customers.

---

## ✨ Features

### 👤 Customer module

- Account registration and login.
- Customer dashboard and profile.
- Find and view available queues.
- Join a queue and generate a digital token.
- View token details and current status.
- Track queue progress and people ahead where queue data is available.
- View previous queue activity in History.
- Receive and view in-app notifications.
- Explore participating shops and available promotions.

### 🛡️ Administrator module

- Administrator account access with role-based checks.
- Admin dashboard and queue activity overview.
- Create and manage queues.
- View queue tokens and manage their status.
- Serve, complete or cancel tokens according to the queue workflow.
- Review queue activity and analytics.
- Manage shop information.
- Create and manage promotions.

### 🔄 Connected application workflow

| Action | Expected application update |
|---|---|
| Administrator creates a queue | The queue becomes available to customers when active and permitted by the database rules. |
| Customer joins a queue | A token is created and associated with the customer and queue. |
| Administrator changes token status | The updated status is reflected in customer-facing token views through database listeners. |
| Token reaches a terminal status | The activity can be reflected in the customer's history. |
| Queue activity changes | Dashboard and analytics views can use the updated queue/token data. |
| Administrator updates shops or promotions | Customer Explore screens can display the latest available information. |

*The exact behaviour depends on the current implementation, Firebase configuration and deployed Realtime Database rules. Test each workflow on connected customer and administrator accounts before a production release.*

---

## 🧭 How It Works

### Customer journey

```text
Open FlowQ
    |
Register / Sign in
    |
Open Find Queue
    |
Choose an available queue
    |
Join the queue
    |
Receive a digital token
    |
Track token and queue status
    |
Attend when the token is called
    |
View completed activity in History
```

### Administrator journey

```text
Sign in as Administrator
    |
Open Admin Dashboard
    |
Create or select a queue
    |
Monitor waiting tokens
    |
Serve / complete / cancel tokens
    |
Review queue activity and analytics
    |
Manage shops and promotions
```

### Simplified system architecture

```text
          CUSTOMER APP                 ADMIN APP
               |                          |
               +------------+-------------+
                            |
                    Firebase services
                            |
              +-------------+-------------+
              |                           |
      Firebase Authentication    Realtime Database
                                          |
                    +---------------------+--------------------+
                    |          |          |         |           |
                  Users      Queues     Tokens  Notifications  Admin
                                                       |
                                             +---------+---------+
                                             |                   |
                                           Shops              Promotions
```

---

## 🛠️ Technology Stack

| Technology | Purpose |
|---|---|
| Android Studio | Android application development |
| Java | Application logic |
| XML | Android layouts and UI resources |
| Material Components | UI components and styling |
| Firebase Authentication | User authentication |
| Firebase Realtime Database | Cloud-hosted application data and live data listeners |
| Google Maps / Location services | Location-related functionality where configured |
| Glide | Image loading |
| RecyclerView | Scrollable lists |
| Git and GitHub | Version control and source-code hosting |

### Android configuration

| Setting | Project configuration |
|---|---|
| Application ID / namespace | `com.example.flowq` |
| Language | Java |
| Minimum SDK | 26 (Android 8.0) |
| Compile SDK | 36 |
| Target SDK | 36 |
| Java compatibility | Java 11 |
| Database | Firebase Realtime Database |

Dependency versions are maintained in the Gradle build files. Refer to those files for the exact versions used by the current project.

---

## 🔥 Firebase Data Design

FlowQ uses **Firebase Realtime Database**, not Cloud Firestore.

| Database path | Purpose |
|---|---|
| `Users` | Customer and administrator profile information and roles |
| `Queues` | Queue details and queue configuration |
| `Tokens` | Token records and their queue status |
| `Notifications` | User-facing in-app notification records |
| `Admin` | Administrator-related data |
| `Analytics` | Queue and activity information used by analytics screens |
| `Shops` | Participating shop information |
| `Promotions` | Shop and service promotion information |
| `Other` | Additional application data, where used |

The exact child fields and relationships are defined by the Android implementation and Firebase data. The repository's `database.rules.json` file contains the project's Realtime Database rules template.

### Real-time update concept

```text
Administrator updates a queue or token
                  |
                  v
       Firebase Realtime Database
                  |
                  v
       Realtime Database listener
                  |
          +-------+-------+
          |               |
          v               v
     Admin screen     Customer screen
          |               |
          +-------+-------+
                  |
           Updated queue view
```

Realtime Database listeners help connected screens observe data changes without requiring the user to manually refresh every screen.

> **Notification note:** The app includes an in-app Notifications module backed by database records. Do not assume that operating-system push notifications are enabled unless Firebase Cloud Messaging and its server-side delivery flow are separately configured.

---

## 🔐 Security and Privacy

The project uses Firebase Authentication and Realtime Database security rules as the foundation for access control.

- Require an authenticated user for protected application data.
- Keep customer and administrator roles separate.
- Restrict administrator operations to authorized administrator accounts.
- Limit customer access to their own profile, tokens and notifications.
- Validate important data fields and allowed token statuses in database rules.
- Do not commit private credentials, service-account files or unrestricted API keys.
- Review and test the deployed Firebase rules before sharing a production build.

### Configure database rules

The repository includes a `database.rules.json` file as a rules reference. Review it carefully and deploy the rules to the correct Firebase Realtime Database instance.

**Important:** Firebase rules must be tested against the actual database structure and every app workflow. A rules file in the repository is not automatically deployed to Firebase.

---

## 📂 Project Structure

```text
Queue-management-system/
|
|-- app/
|   |-- build.gradle.kts
|   |-- google-services.json
|   |
|   |-- src/
|       |-- main/
|           |-- AndroidManifest.xml
|           |
|           |-- java/com/example/flowq/
|           |   |-- Activities
|           |   |-- Adapters
|           |   |-- Models
|           |   |-- Helpers
|           |
|           |-- res/
|               |-- drawable/
|               |-- layout/
|               |-- menu/
|               |-- mipmap/
|               |-- values/
|
|-- database.rules.json
|-- build.gradle.kts
|-- settings.gradle.kts
|-- gradle/
|-- README.md
```

The names above describe the main project areas; consult Android Studio's Project view for the complete current file tree.

---

## ⚙️ Setup and Installation

### Prerequisites

- Android Studio with a compatible Android SDK.
- JDK 11 or a compatible JDK configured in Android Studio.
- A physical Android device or emulator running Android 8.0 (API 26) or later.
- A Firebase project with the required Android app registered.

### 1. Clone the repository

```bash
git clone https://github.com/aaryak537/Queue-management-system.git
cd Queue-management-system
```

### 2. Open the project

1. Launch Android Studio.
2. Select **Open**.
3. Choose the cloned `Queue-management-system` directory.
4. Allow Gradle sync to finish.
5. Resolve any SDK or dependency prompts shown by Android Studio.

### 3. Connect Firebase

1. Create or open a project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app using the application ID `com.example.flowq`.
3. Download the Firebase `google-services.json` configuration file.
4. Place it in the app module directory: `app/google-services.json`.
5. Enable Firebase Authentication providers required by the app.
6. Create a Firebase Realtime Database instance.
7. Review and deploy the project's Realtime Database rules to that instance.

Do not upload personal Firebase credentials or service-account private keys to a public repository. If a configuration file or key has already been exposed, review its access restrictions and rotate credentials where appropriate.

### 4. Configure Google Maps (if using map features)

1. Create an API key in Google Cloud Console.
2. Enable the required Maps SDK and location-related APIs.
3. Restrict the key to the Android application and its signing certificate fingerprints.
4. Apply API restrictions so the key can only access the services the app needs.

Never use an unrestricted Maps API key in a public release.

### 5. Build and run

1. Connect an Android device with USB debugging enabled or start an emulator.
2. Select the `app` run configuration.
3. Build and run the application from Android Studio.

Minimum supported Android version: **Android 8.0 (API 26)**.

---

## 🧪 Testing Checklist

Before presenting or releasing the app, verify the following on the configured Firebase project:

### Authentication
- [ ] Customer registration and login work.
- [ ] Administrator access is restricted to authorized accounts.
- [ ] Sign-out and session handling work correctly.

### Customer queue flow
- [ ] Active queues created by an administrator appear in Find Queue.
- [ ] A customer can join an available queue.
- [ ] A token is created with the correct customer and queue association.
- [ ] My Queues and My Tokens show the expected information.
- [ ] Token status and queue position update after administrator actions.
- [ ] Completed or cancelled activity appears correctly in History.

### Administrator flow
- [ ] An administrator can create and manage queues.
- [ ] The administrator can serve and update tokens.
- [ ] Queue counters and dashboard activity reflect database changes.
- [ ] Analytics display the intended date ranges and values.

### Notifications and Explore
- [ ] In-app notifications are created and displayed for the intended events.
- [ ] Users can mark notifications as read.
- [ ] Active shops appear in Explore.
- [ ] Promotion changes are reflected in the customer-facing screen.

### Security and reliability
- [ ] Customer accounts cannot perform administrator-only actions.
- [ ] Users cannot read or modify another customer's private records.
- [ ] Realtime Database rules allow valid operations and reject unauthorized ones.
- [ ] Screens handle empty, loading, offline and error states.
- [ ] The app builds successfully and has been tested on a device or emulator.

---

## 🌆 FlowQ and Smart Cities

FlowQ fits into the broader idea of **IoT for Smart Cities** by helping local service providers manage customer flow and reduce unnecessary crowding.

The current Android application focuses on software-based queue management using Firebase. It does not require dedicated queue hardware for its core digital-token workflow.

### Possible future IoT integration

The following are proposed extensions, not claims about currently implemented hardware:

- **ESP32-based counters:** collect service-area or occupancy data.
- **Sensors:** estimate the number of people in a waiting area.
- **Electronic displays:** show the currently serving token in a physical service location.
- **IoT-to-cloud integration:** send sensor readings to a backend for monitoring and analysis.

These additions could complement the mobile app while keeping digital queue access at the centre of the system.

---

## 🏪 Business Model

FlowQ can support participating local businesses and service providers through an optional listing and promotion model.

| Offering | Potential model |
|---|---|
| Basic queue management | Core service for participating providers |
| Shop listing | Paid listing or subscription for administrators/businesses |
| Featured promotions | Paid promotional placement for participating shops |
| Future integrations | Optional IoT hardware and deployment services |

The shop-listing and promotion model is a proposed monetization approach for the project. Actual pricing, payments and commercial operations would require a separate implementation.

---

## 🔮 Future Enhancements

- More accurate waiting-time estimation using historical queue activity.
- QR-based walk-in check-in.
- Customer feedback and service ratings.
- A customer option to report that they are running late.
- Dedicated electronic queue displays.
- ESP32 and sensor integration for occupancy monitoring.
- Stronger automated testing and release workflows.
- Production-grade notification delivery and monitoring.

---

## 🤝 Contributing

Contributions, bug reports and suggestions are welcome.

1. Fork the repository.
2. Create a feature branch.
3. Make focused changes.
4. Test the affected workflow.
5. Commit and push your changes
