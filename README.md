# 캠퍼스 택시 (Campus Taxi)

[한국어](#한국어) · [English](#english)

## 한국어

캠퍼스 택시는 계명대학교 성서캠퍼스를 배경으로 한 Kotlin·XML 기반 Android 캡스톤 프로젝트입니다. 제공된 Figma 화면과 마스코트를 적용했으며, 앱의 기본 언어는 한국어입니다. 수업용 지점 두 곳과 일반형·대형 차량으로 예약을 체험할 수 있습니다. 경로 미리보기는 1.25km, 4분으로 표시되며, 배차와 결제는 시뮬레이션입니다.

### 최종 제출물

[최종 제출 릴리스](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/latest)에서 시연 APK, 화면 녹화, 소스 ZIP 및 검증 자료를 받을 수 있습니다.

[한국어 자막 시연 영상](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/latest/download/CampusTaxi-demo.mp4)은 왼쪽에 로컬 Firebase의 실제 변경 기록을, 오른쪽에 Android 앱 화면을 보여줍니다. 같은 요청 ID로 예약과 운행을 대조하고, 차량의 두 이동 구간, 모의 결제와 영수증, 취소 승인 및 계정별 이용 내역을 확인할 수 있습니다.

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

1. 프로젝트 ZIP을 풀고 저장소 루트에서 **Start Demo.cmd**를 실행합니다. 처음 실행할 때는 Firebase CLI와 에뮬레이터를 받기 위한 인터넷 연결이 필요합니다. Node.js 20 이상과 JDK 17 이상을 사용합니다.
2. Android Studio에서 같은 루트 폴더를 엽니다. Android SDK Platform 35를 설치하고 API 35 Android 가상 기기를 선택한 뒤 **Run**을 누릅니다. 로컬 서버가 켜진 상태에서 테스트 계정을 만들면 바로 예약할 수 있습니다.

Windows 터미널에서 직접 실행하려면 아래 명령을 사용합니다. macOS나 Linux에서는 `npx.cmd` 대신 `npx`를 사용합니다. 이 명령이 Firebase Authentication, Realtime Database와 데모 배차를 함께 시작합니다. 앱을 사용하는 동안 터미널을 열어 둡니다. [Firebase Local Emulator Suite](https://firebase.google.com/docs/emulator-suite/connect_and_prototype)

```powershell
npx.cmd --yes firebase-tools@14.27.0 emulators:exec --project demo-campustaxi --only auth,database "node tools/demo-dispatch.mjs"
```

`firebase.properties`가 없는 프로젝트는 Debug 빌드에서 기본으로 로컬 Firebase를 사용합니다. `firebase.properties`를 준비한 수업용 빌드는 해당 Firebase 프로젝트에 연결합니다. 필요하면 `-PfirebaseEmulator=true` 또는 `-PfirebaseEmulator=false`로 Debug 연결을 지정할 수 있습니다.

Android 가상 기기는 `10.0.2.2`로 PC의 Firebase에 연결합니다. 실제 Android 기기에서 로컬 데모를 실행할 때는 해당 기기에 `adb reverse tcp:9099 tcp:9099`와 `adb reverse tcp:9000 tcp:9000`을 설정합니다. [Emulator Suite UI](http://localhost:4000)에서 데모 계정과 배차 기록을 확인할 수 있습니다.

### 수업 평가용 수동 배차

로컬에서 PDF의 수동 배차 절차를 확인하려면 **자동 데모 터미널을 종료한 뒤** 아래 명령으로 Firebase를 시작합니다. 수업용 Firebase 프로젝트를 구성한 경우 Firebase Console을 사용합니다. 로컬 수동 모드에서는 [Emulator Suite의 Realtime Database](http://localhost:4000)에서 테스트 요청의 운행 상태를 직접 편집할 수 있습니다.

```powershell
& ".\Start Demo.cmd" --manual
```

macOS나 Linux에서는 `npx --yes firebase-tools@14.27.0 emulators:start --project demo-campustaxi --only auth,database`로 실행합니다.

### 데모 차량 배차

1. 테스트 계정을 등록합니다. 서로 다른 두 지점을 선택하고 경로와 예상 요금을 확인한 뒤 예약을 요청합니다.
2. **계정** 화면에서 사용자 UID를, **예약** 화면에서 요청 ID를 복사합니다. `bookingRequests/<uid>/<requestId>`에 필드 8개가 있는 요청 데이터가 저장되었는지 확인합니다.
3. 로컬 자동 배차는 `SEARCHING`(1)으로 시작해서 약 2초 뒤 `ASSIGNED`(2)로 바뀝니다. 출발지 도착 후 약 3초 동안 정차한 뒤 목적지까지 이동합니다. 수업용 Firebase에서 직접 배차할 때는 `trips/<uid>/<requestId>`에 `status`, `fareWon`, `driver`, `updatedAt`, `note`를 추가합니다. 최초 상태는 `SEARCHING`, `updatedAt`은 `1`로 설정하고 기사 이름과 차량 요금(일반형 `5400`, 대형 `7400`)을 입력합니다.
4. 로컬 자동 배차에서는 출발지 도착(`ARRIVING`), 목적지로 이동(`IN_PROGRESS`), 운행 완료(`COMPLETED`)가 차례대로 자동 반영됩니다. 수업용 Firebase에서 직접 배차할 때는 `ASSIGNED`, `ARRIVING`, `IN_PROGRESS`, `COMPLETED` 순서로 상태를 바꾸고, 단계마다 `updatedAt`과 `note`를 갱신합니다. **이용 내역**에서 운행 기록을 열어 모의 결제를 진행한 뒤 영수증을 다시 열어 확인합니다.
5. 새로 예약한 건에서 **예약 취소**를 열어 **예약 유지**를 눌렀을 때 취소 요청이 생성되지 않는지 확인합니다. **취소 요청**을 누르면 `cancellationRequests/<uid>/<requestId>/reason`이 저장됩니다. 수동 배차에서는 운행 상태를 `CANCELLED`로 바꾸고 `updatedAt`을 증가시킵니다.
6. 거절 시연은 `ARRIVING`에서 취소를 요청한 뒤 운행 상태를 `IN_PROGRESS`로 바꾸고 거절 사유를 `note`에 기록합니다. 차량 없음 시연은 새 요청을 `SEARCHING`에서 `NO_DRIVERS`로 변경합니다. 취소와 차량 없음 기록은 **기타 결과**에 표시됩니다.

**수동 입력 순서**

한 요청의 데이터 전체를 한 번에 저장하거나, 필드를 하나씩 편집할 때는 `note`와 `updatedAt`을 먼저 변경한 뒤 `status`를 마지막에 저장하세요. 앱은 종료 상태를 처음 수신한 시점의 기록을 보관합니다. `updatedAt`은 단계별로 증가하는 숫자입니다.

**차량 이동 시뮬레이션**

자동 배차에서는 `trips`에 구간별 시작 시각과 소요 시간을 기록합니다. 앱이 이 값으로 지도 위 차량 위치와 남은 시간을 계산합니다. 출발지까지 약 15초(`approach`), 출발지 정차 약 3초(`ARRIVING`, 3), 목적지까지 약 20초(`journey`, `IN_PROGRESS`, 4)를 거쳐 `COMPLETED`(5)가 됩니다. 실제 GPS는 수집하지 않습니다. 수동 배차는 PDF의 기본 필드 5개만으로 동작합니다.

모의 결제 여부와 이용 내역은 Room으로 기기에 저장하며 로그인한 사용자의 UID별로 분리합니다. 예약 상태 글자 크기 설정은 DataStore에 저장합니다. 지도를 표시하려면 네트워크 연결이 필요합니다. [OpenStreetMap 지도 데이터 출처](https://www.openstreetmap.org/copyright)

### 검증 환경

Java 17과 Android SDK 35에서 앱을 빌드하고 PDF의 JVM 단위 테스트 6개와 차량 이동 시간 테스트 1개를 실행합니다. 시연에는 x86_64 Android 15(API 35) Google APIs 에뮬레이터와 Firebase Local Emulator Suite를 사용했습니다. 시연 APK는 로컬 Firebase가 기본인 Debug 빌드로 생성했습니다. 수업용 Firebase 연결과 이메일 발송은 평가에 사용하는 Firebase 프로젝트의 설정에 따릅니다.

---

## English

Campus Taxi is a Kotlin and XML Android capstone for the Keimyung University Seongseo campus. The Android screens use the supplied Campus Taxi Figma references and mascot. Korean is the default interface language. Booking uses the two classroom stops, Standard and Large rides, and a 1.25 km, four-minute schematic preview. Dispatch and payments are simulations.

### Final submission

Download the demo APK, screen recording, source archive and verification materials from the [final submission release](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/latest).

The [Korean-captioned demo](https://github.com/SeungJun221/Java_Programming_Final_Exam_Project/releases/latest/download/CampusTaxi-demo.mp4) pairs actual local Firebase events on the left with the Android recording on the right. Follow the same request ID through dispatch, both vehicle movements, simulated payment, receipt reopening, accepted cancellation and account switching.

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

1. Extract the project ZIP and run **Start Demo.cmd** from the repository root. The first run needs an internet connection to download Firebase CLI and the emulators. Use Node.js 20+ and JDK 17+.
2. Open the same project folder in Android Studio. Install Android SDK Platform 35, select an API 35 Android virtual device, and press **Run**. Once the local services are running, create a demo account and book a ride.

For terminal startup, run the command below. On macOS and Linux, use `npx` in place of `npx.cmd`. It starts Firebase Auth, Realtime Database, and the automated dispatch worker together. Keep the terminal open while using the app. [Firebase Local Emulator Suite](https://firebase.google.com/docs/emulator-suite/connect_and_prototype)

```powershell
npx.cmd --yes firebase-tools@14.27.0 emulators:exec --project demo-campustaxi --only auth,database "node tools/demo-dispatch.mjs"
```

Debug builds use local Firebase by default when `firebase.properties` is absent. A classroom build connects to the Firebase project specified in that file. Use `-PfirebaseEmulator=true` or `-PfirebaseEmulator=false` to select the Debug backend explicitly when needed.

Android virtual devices reach the host Firebase emulators through `10.0.2.2`. On a physical Android device, use `adb reverse tcp:9099 tcp:9099` and `adb reverse tcp:9000 tcp:9000` for the local demo. The [Emulator Suite UI](http://localhost:4000) displays demo accounts and trip records.

### Manual dispatch for grading

To follow the PDF locally, close the automatic demo terminal and start Firebase with the command below. With a configured classroom Firebase project, use Firebase Console. In local manual mode, edit only the test trip under Realtime Database in the [Emulator Suite UI](http://localhost:4000).

```powershell
& ".\Start Demo.cmd" --manual
```

On macOS or Linux use `npx --yes firebase-tools@14.27.0 emulators:start --project demo-campustaxi --only auth,database`.

### Dispatch a demo ride

1. Register a test account. Choose two different stops, preview the route and review the estimate. Request the ride.
2. Copy the UID from **계정** (Account) and the request ID from **예약** (Book). Confirm an eight-field object exists under `bookingRequests/<uid>/<requestId>`.
3. Local dispatch starts at `SEARCHING` (1) and changes to `ASSIGNED` (2) after about two seconds. It pauses about three seconds at pickup before departing for the destination. To dispatch manually with classroom Firebase, add `status`, `fareWon`, `driver`, `updatedAt`, and `note` under `trips/<uid>/<requestId>`. Start with `SEARCHING`, revision `1`, a driver name, and a fare of `5400` for Standard or `7400` for Large.
4. Local dispatch advances through `ARRIVING`, `IN_PROGRESS` and `COMPLETED` automatically. For manual dispatch in classroom Firebase, advance through `ASSIGNED`, `ARRIVING`, `IN_PROGRESS` and `COMPLETED`. Increase `updatedAt` by one and update the note for each step. In **이용 내역** (Activity), open the record to simulate payment and reopen the receipt.
5. Open **예약 취소** (Cancel ride) on a new booking. Verify that **예약 유지** (Keep ride) leaves no cancellation request. Choose **취소 요청** (Request cancellation) and check `cancellationRequests/<uid>/<requestId>/reason`. In manual dispatch, set the trip to `CANCELLED` and increase its revision.
6. To demonstrate rejection, request cancellation in `ARRIVING`, advance to `IN_PROGRESS`, and record the rejection in `note`. On a fresh `SEARCHING` trip, use `NO_DRIVERS` to demonstrate no availability. Cancelled and no-driver trips appear under **기타 결과** (Other outcomes).

**Manual edits**

Write the entire trip at its request ID in one operation or update `note` and `updatedAt` before saving `status` last. The app keeps the first terminal snapshot it receives. The revision counter increments at each step.

**Vehicle simulation**

Local dispatch writes the start and duration of each leg under `trips`. The app calculates marker positions and countdowns from these values without collecting GPS data. The taxi approaches for about 15 seconds (`approach`), waits for about three seconds (`ARRIVING`, 3), then travels for about 20 seconds (`journey`, `IN_PROGRESS`, 4) before reaching `COMPLETED` (5). Manual dispatch works with the five fields in the PDF.

History and simulated payment status are stored on the device with Room and scoped to the signed-in UID. The larger booking status preference is stored with DataStore. The interactive basemap requires network access. Map data is provided by [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

### Verification environment

The Android build, six PDF tests and the additional vehicle timing test run with Java 17 and Android SDK 35. The device demonstration uses an x86_64 Android 15 (API 35) Google APIs emulator and the Firebase Local Emulator Suite. The demonstration APK is a Debug build using the local Firebase backend. Classroom Firebase setup and the corresponding email delivery depend on the evaluator's Firebase project.
