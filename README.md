# Campus Taxi

Campus Taxi is a Kotlin and XML Android capstone for the Keimyung University Seongseo campus. The Android screens use the supplied Campus Taxi Figma references and mascot. Korean is the default interface language. Booking uses the two classroom stops, Standard and Large rides, and a 1.25 km, four-minute schematic preview. Dispatch and payments are simulations.

## Open in Android Studio

Open this repository's root folder in Android Studio. Install Android SDK Platform 35 and select JDK 17 as the Gradle JDK. The project uses package `edu.kmu.campustaxi`, Gradle 8.9, Android Gradle Plugin 8.7.2, Kotlin 1.9.24 and minSdk 26.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

The build places the APK at `app/build/outputs/apk/debug/app-debug.apk` and the test report at `app/build/reports/tests/testDebugUnitTest/index.html`. Use `./gradlew` on macOS or Linux.

## Connect a classroom Firebase project

1. Add an Android app with package `edu.kmu.campustaxi` in Firebase Console. Download its `google-services.json` and find the Android client for that package.
2. Copy `firebase.properties.example` to `firebase.properties`. Set `API_KEY` from the matching client's `api_key[0].current_key`, `APP_ID` from `client_info.mobilesdk_app_id`, and `PROJECT_ID` from `project_info.project_id`.
3. Enable Email/Password in Firebase Authentication. Create a locked Realtime Database, publish `database.rules.json`, and set `DATABASE_URL` to the exact HTTPS URL shown in the console. Rebuild and reinstall the app.

The app initializes Firebase from these properties. The checked-in example contains placeholders. See the [Firebase Android setup](https://firebase.google.com/docs/android/setup).

## Run the local demo

Start Firebase Auth and Realtime Database with Firebase CLI and JDK 17 or newer. The demo project uses the checked-in rules and needs no Firebase account.

```powershell
firebase emulators:start --project demo-campustaxi --only auth,database
```

In a second terminal, select the intended Android device in ADB. Use `adb -s <serial>` when multiple devices are attached.

```powershell
adb reverse tcp:9099 tcp:9099
adb reverse tcp:9000 tcp:9000
.\gradlew.bat assembleDebug testDebugUnitTest -PfirebaseEmulator=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The emulator build uses localhost. Open the [Emulator Suite UI](http://localhost:4000) for test accounts, password reset codes and database records. The local APK uses the same Android application ID as the classroom APK, so use a separate test device or Android virtual device when switching backends. [Firebase Local Emulator Suite](https://firebase.google.com/docs/emulator-suite/connect_and_prototype)

## Dispatch a demo ride

1. Register a test account. Choose two different stops, preview the route and review the estimate. Request the ride.
2. Copy the UID from **계정** (Account) and the request ID from **예약** (Book). Confirm an eight-field object exists under `bookingRequests/<uid>/<requestId>`.
3. Under `trips/<uid>/<requestId>`, add `status`, `fareWon`, `driver`, `updatedAt`, and `note`. Use `SEARCHING` with revision `1`, `Demo Driver` and a fare of `5400` for Standard or `7400` for Large.
4. Advance through `ASSIGNED`, `ARRIVING`, `IN_PROGRESS`, and `COMPLETED`. Increase `updatedAt` by one and update the note for each step. In **이용 내역** (Activity), open the record to simulate payment and reopen the receipt.
5. On a new request, select **예약 취소** (Cancel ride) and submit the cancellation. Verify `cancellationRequests/<uid>/<requestId>/reason`. Set that trip to `CANCELLED` and increase its revision. The record appears under **기타 결과** (Other outcomes).

History is stored on the device with Room and scoped to the signed-in UID. The larger booking status preference is stored with DataStore. The interactive basemap requires network access. Map data is provided by [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

## Verification environment

The Android build and six supplied JVM tests run with Java 17 and Android SDK 35. The device demonstration uses an x86_64 Android 15 (API 35) Google APIs emulator and the Firebase Local Emulator Suite. The demonstration APK is built with `-PfirebaseEmulator=true`. Classroom Firebase setup and the corresponding email delivery depend on the evaluator's Firebase project.
