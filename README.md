# 캠퍼스 택시 (Campus Taxi)

[한국어](#한국어) · [English](#english)

## 한국어

캠퍼스 택시는 계명대학교 성서캠퍼스를 배경으로 한 Kotlin·XML 기반 Android 캡스톤 프로젝트입니다. 제공된 Figma 화면과 마스코트를 적용했으며, 앱의 기본 언어는 한국어입니다. 수업용 지점 두 곳과 일반형·대형 차량으로 예약을 체험할 수 있습니다. 경로 미리보기는 1.25km, 4분으로 표시되며, 배차와 결제는 시뮬레이션입니다.

### 최종 제출물

[최종 제출 릴리스](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/tag/campus-taxi-final)에서 시연 APK, 화면 녹화, 소스 ZIP 및 검증 자료를 받을 수 있습니다.

### Android Studio에서 열기

이 저장소의 루트 폴더를 Android Studio에서 엽니다. Android SDK Platform 35를 설치하고 Gradle JDK로 JDK 17을 선택합니다. 패키지 이름은 `edu.kmu.campustaxi`이며, Gradle 8.9, Android Gradle Plugin 8.7.2, Kotlin 1.9.24와 최소 SDK 26을 사용합니다.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

빌드한 APK는 `app/build/outputs/apk/debug/app-debug.apk`에서, 테스트 보고서는 `app/build/reports/tests/testDebugUnitTest/index.html`에서 확인할 수 있습니다. macOS 또는 Linux에서는 `./gradlew`를 사용합니다.

### 수업용 Firebase 프로젝트 연결

1. Firebase Console에서 패키지 이름이 `edu.kmu.campustaxi`인 Android 앱을 추가합니다. `google-services.json`을 내려받고 해당 패키지의 Android 클라이언트를 찾습니다.
2. `firebase.properties.example`을 `firebase.properties`로 복사합니다. 클라이언트의 `api_key[0].current_key`를 `API_KEY`에, `client_info.mobilesdk_app_id`를 `APP_ID`에, `project_info.project_id`를 `PROJECT_ID`에 입력합니다.
3. Firebase Authentication에서 이메일/비밀번호 로그인을 활성화합니다. 잠금 모드로 Realtime Database를 생성하고 `database.rules.json`의 규칙을 게시합니다. 콘솔에 표시된 HTTPS URL을 그대로 `DATABASE_URL`에 입력한 뒤 앱을 다시 빌드하고 설치합니다.

앱은 이 설정값으로 Firebase를 초기화합니다. 저장소의 예제 파일에는 입력할 항목이 표시되어 있습니다. [Firebase Android 설정 안내](https://firebase.google.com/docs/android/setup)

### 로컬 데모 실행

Firebase CLI와 JDK 17 이상을 사용해 Firebase Authentication과 Realtime Database 에뮬레이터를 시작합니다. 데모는 저장소의 데이터베이스 규칙을 사용하며 Firebase 계정 없이 실행할 수 있습니다.

```powershell
firebase emulators:start --project demo-campustaxi --only auth,database
```

다른 터미널에서 데모 앱을 빌드하고 Android 에뮬레이터에 설치합니다. 연결된 기기가 여러 대라면 `adb -s <serial>`로 에뮬레이터를 지정합니다.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest -PfirebaseEmulator=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Android Studio 에뮬레이터는 `10.0.2.2`를 통해 PC의 Firebase 에뮬레이터에 연결합니다. 실제 Android 기기에서 데모를 실행하려면 해당 기기에 `adb reverse tcp:9099 tcp:9099`와 `adb reverse tcp:9000 tcp:9000`을 설정합니다. [Emulator Suite UI](http://localhost:4000)에서 테스트 계정, 비밀번호 재설정 코드, 데이터베이스 기록을 확인할 수 있습니다. 로컬 APK와 수업용 APK의 Android 애플리케이션 ID가 같으므로, 연결할 Firebase 환경을 바꿀 때는 별도의 테스트 기기나 Android 가상 기기를 사용합니다. [Firebase Local Emulator Suite 안내](https://firebase.google.com/docs/emulator-suite/connect_and_prototype)

로컬 데모에서 예약 접수 후 자동으로 배차하려면 Firebase를 실행한 상태에서 별도 터미널에 아래 명령을 실행합니다. Node.js 20 이상이 필요합니다. 배차가 완료되면 지도에 데모 차량의 위치와 출발지까지 남은 시간이 표시됩니다. 데모 차량은 약 15초 뒤 출발지에 도착합니다. 약 3초 동안 탑승을 기다린 뒤 목적지까지 이동하며, 약 20초 뒤 운행이 자동으로 완료됩니다.

```powershell
node tools/demo-dispatch.mjs
```

### 데모 차량 배차

1. 테스트 계정을 등록합니다. 서로 다른 두 지점을 선택하고 경로와 예상 요금을 확인한 뒤 예약을 요청합니다.
2. **계정** 화면에서 사용자 UID를, **예약** 화면에서 요청 ID를 복사합니다. `bookingRequests/<uid>/<requestId>`에 필드 8개가 있는 요청 데이터가 저장되었는지 확인합니다.
3. 로컬 자동 배차를 실행했다면 예약 접수 약 2초 뒤에 `ASSIGNED` 상태가 표시됩니다. 수업용 Firebase에서 직접 배차할 때는 `trips/<uid>/<requestId>`에 `status`, `fareWon`, `driver`, `updatedAt`, `note`를 추가합니다. 최초 상태는 `SEARCHING`, `updatedAt`은 `1`로 설정하고 기사 이름과 차량 요금(일반형 `5400`, 대형 `7400`)을 입력합니다.
4. 로컬 자동 배차에서는 출발지 도착(`ARRIVING`), 목적지로 이동(`IN_PROGRESS`), 운행 완료(`COMPLETED`)가 차례대로 자동 반영됩니다. 수업용 Firebase에서 직접 배차할 때는 `ASSIGNED`, `ARRIVING`, `IN_PROGRESS`, `COMPLETED` 순서로 상태를 바꾸고, 단계마다 `updatedAt`과 `note`를 갱신합니다. **이용 내역**에서 운행 기록을 열어 모의 결제를 진행한 뒤 영수증을 다시 열어 확인합니다.
5. 새로 예약한 건에서 **예약 취소**를 선택해 취소를 요청합니다. `cancellationRequests/<uid>/<requestId>/reason`을 확인한 뒤 해당 운행을 `CANCELLED`로 바꾸고 `updatedAt`을 증가시킵니다. 취소 기록은 **기타 결과**에 표시됩니다.

이용 내역은 Room으로 기기에 저장하며 로그인한 사용자의 UID별로 분리합니다. 예약 상태 글자 크기 설정은 DataStore에 저장합니다. 지도를 표시하려면 네트워크 연결이 필요합니다. [OpenStreetMap 지도 데이터 출처](https://www.openstreetmap.org/copyright)

### 검증 환경

Java 17과 Android SDK 35에서 앱을 빌드하고 제공된 JVM 단위 테스트 6개를 실행합니다. 시연에는 x86_64 Android 15(API 35) Google APIs 에뮬레이터와 Firebase Local Emulator Suite를 사용했습니다. 시연 APK는 `-PfirebaseEmulator=true` 옵션으로 빌드했습니다. 수업용 Firebase 연결과 이메일 발송은 평가에 사용하는 Firebase 프로젝트의 설정에 따릅니다.

---

## English

Campus Taxi is a Kotlin and XML Android capstone for the Keimyung University Seongseo campus. The Android screens use the supplied Campus Taxi Figma references and mascot. Korean is the default interface language. Booking uses the two classroom stops, Standard and Large rides, and a 1.25 km, four-minute schematic preview. Dispatch and payments are simulations.

### Final submission

Download the demo APK, screen recording, source archive and verification materials from the [final submission release](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/tag/campus-taxi-final).

### Open in Android Studio

Open this repository's root folder in Android Studio. Install Android SDK Platform 35 and select JDK 17 as the Gradle JDK. The project uses package `edu.kmu.campustaxi`, Gradle 8.9, Android Gradle Plugin 8.7.2, Kotlin 1.9.24 and minSdk 26.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

The build places the APK at `app/build/outputs/apk/debug/app-debug.apk` and the test report at `app/build/reports/tests/testDebugUnitTest/index.html`. Use `./gradlew` on macOS or Linux.

### Connect a classroom Firebase project

1. Add an Android app with package `edu.kmu.campustaxi` in Firebase Console. Download its `google-services.json` and find the Android client for that package.
2. Copy `firebase.properties.example` to `firebase.properties`. Set `API_KEY` from the matching client's `api_key[0].current_key`, `APP_ID` from `client_info.mobilesdk_app_id`, and `PROJECT_ID` from `project_info.project_id`.
3. Enable Email/Password in Firebase Authentication. Create a locked Realtime Database, publish `database.rules.json`, and set `DATABASE_URL` to the exact HTTPS URL shown in the console. Rebuild and reinstall the app.

The app initializes Firebase from these properties. The checked-in example contains placeholders. See the [Firebase Android setup](https://firebase.google.com/docs/android/setup).

### Run the local demo

Start Firebase Auth and Realtime Database with Firebase CLI and JDK 17 or newer. The demo project uses the checked-in rules and needs no Firebase account.

```powershell
firebase emulators:start --project demo-campustaxi --only auth,database
```

In a second terminal, build and install the demo on the Android emulator. Use `adb -s <serial>` when multiple devices are attached.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest -PfirebaseEmulator=true
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The Android Studio emulator connects to the host Firebase emulators through `10.0.2.2`. To run the demo on a physical Android device, set up `adb reverse tcp:9099 tcp:9099` and `adb reverse tcp:9000 tcp:9000` on that device. Open the [Emulator Suite UI](http://localhost:4000) for test accounts, password reset codes and database records. The local APK uses the same Android application ID as the classroom APK, so use a separate test device or Android virtual device when switching backends. [Firebase Local Emulator Suite](https://firebase.google.com/docs/emulator-suite/connect_and_prototype)

For automatic demo dispatch, keep Firebase running and run this command in a separate terminal using Node.js 20 or newer. Once assigned, the demo taxi moves toward the selected pickup on the map with a live countdown, arriving after about 15 seconds. It waits about three seconds for simulated boarding, then follows the map route to the destination and completes the trip after about 20 seconds.

```powershell
node tools/demo-dispatch.mjs
```

### Dispatch a demo ride

1. Register a test account. Choose two different stops, preview the route and review the estimate. Request the ride.
2. Copy the UID from **계정** (Account) and the request ID from **예약** (Book). Confirm an eight-field object exists under `bookingRequests/<uid>/<requestId>`.
3. With local dispatch running, the ride shows `ASSIGNED` about two seconds after receipt. To dispatch manually with classroom Firebase, add `status`, `fareWon`, `driver`, `updatedAt`, and `note` under `trips/<uid>/<requestId>`. Start with `SEARCHING`, revision `1`, a driver name, and a fare of `5400` for Standard or `7400` for Large.
4. Local dispatch advances through `ARRIVING`, `IN_PROGRESS` and `COMPLETED` automatically. For manual dispatch in classroom Firebase, advance through `ASSIGNED`, `ARRIVING`, `IN_PROGRESS` and `COMPLETED`. Increase `updatedAt` by one and update the note for each step. In **이용 내역** (Activity), open the record to simulate payment and reopen the receipt.
5. On a new request, select **예약 취소** (Cancel ride) and submit the cancellation. Verify `cancellationRequests/<uid>/<requestId>/reason`. Set that trip to `CANCELLED` and increase its revision. The record appears under **기타 결과** (Other outcomes).

History is stored on the device with Room and scoped to the signed-in UID. The larger booking status preference is stored with DataStore. The interactive basemap requires network access. Map data is provided by [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

### Verification environment

The Android build and six supplied JVM tests run with Java 17 and Android SDK 35. The device demonstration uses an x86_64 Android 15 (API 35) Google APIs emulator and the Firebase Local Emulator Suite. The demonstration APK is built with `-PfirebaseEmulator=true`. Classroom Firebase setup and the corresponding email delivery depend on the evaluator's Firebase project.
