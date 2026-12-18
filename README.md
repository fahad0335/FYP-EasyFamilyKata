<p align="center">
  <img src="app/src/main/ic_launcher-playstore.png" width="104" height="104" alt="EasyFamilyKata app icon">
</p>

<h1 align="center">EasyFamilyKata</h1>

<p align="center">
  An offline family budget and expense tracker for a shared Android phone
</p>

<p align="center">
  <strong>Version 1.2</strong> · Android 7.0+ · Kotlin · Jetpack Compose · SQLite
</p>

EasyFamilyKata is a final-year project that lets a household manage a monthly budget in Pakistani rupees (PKR). The family head plans the budget, approves members and assigns allowances. Each member signs in separately to record purchases and review their own spending.

All accounts and transactions live on **one phone**. The app works in airplane mode and needs no backend deployment, API keys or cloud database.

[Run the app](#run-the-app) · [Try a family budget](#try-a-family-budget) · [How it works](#how-it-works) · [Tests](#tests)

## Run the app

Use Android Studio with **JDK 21** as the Gradle JDK, Android SDK 36, and a phone or emulator running Android 7.0 (API 24) or later. The repository includes the Gradle 8.13 wrapper. The first build may need an internet connection to download dependencies.

```sh
git clone https://github.com/fahad0335/FYP-EasyFamilyKata.git
cd FYP-EasyFamilyKata
```

1. Open the cloned folder containing `settings.gradle.kts` in Android Studio. The Gradle project appears as **FamFin AI**.
2. Let Gradle sync, select the **app** configuration, choose a device and press **Run**.
3. Tap **Get Started**. Choose **Sign up** to create a persistent account, or try **Offline demo** to explore sample data. Demo changes disappear when you exit the demo. Only debug builds include the demo.

To build the debug APK from a terminal, run the command for your platform.

| Platform | Command |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat :app:assembleDebug` |
| macOS or Linux | `./gradlew :app:assembleDebug` |

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The Android application ID is `com.tfdev.easyfamilykata`.

## Try a family budget

1. **Create a household.** Sign up as **Family Head**. Save your private recovery code, then enter the month, opening balance, income and budget. You can start with zero members. Set category limits in **Budget**.
2. **Request membership.** Copy the family code from **Family**. Log out using the account icon on Home. On the same phone, sign up as **Family Member** with a different email and the family code.
3. **Approve and allocate.** Sign back in as the head. Open **Family → Join requests**, check the name and email, and approve the member. Open their details and choose **Edit Budget** to assign an allowance for the selected month.
4. **Record a purchase.** Log in as the member and tap **+** in **My Expenses**. Enter a short note, category and amount in whole rupees.
5. **Review the result.** Use the month arrows or tap the month to choose another year. Filter **Expense history** by category, then open **Insights** to review the charts and forecast.

### How allowances affect the totals

An allowance sets a limit. Only purchases count toward household spending. For a household budget of ₨50,000 and a member allowance of ₨5,000, the same purchase appears in both views.

| Activity | Household budget left | Member allowance left |
| --- | ---: | ---: |
| Head assigns the allowance | ₨50,000 | ₨5,000 |
| Member spends ₨800 on groceries | ₨49,200 | ₨4,200 |
| Head spends ₨2,000 on utilities | ₨47,200 | ₨4,200 |

The head sees all household expenses and each member’s remaining allowance. Members see only their own records. Household category limits apply to everyone’s purchases combined. Personal category limits apply to the member’s own expenses.

## How it works

The Compose screens share state through `AppViewModel`. The on-device service checks the active session and account role before reading or writing SQLite records. Operations that change related records run in a transaction.

| Component | Responsibility |
| --- | --- |
| [MainNavigation](app/src/main/java/com/tfdev/easyfamilykata/ui/navigation/MainNavigation.kt) | Routes each role to its available screens and coordinates the selected month. |
| [AppViewModel](app/src/main/java/com/tfdev/easyfamilykata/AppViewModel.kt) | Refreshes budgets, expense lists, totals and member details. |
| [PhoneStore](app/src/main/java/com/tfdev/easyfamilykata/storage/PhoneStore.kt) | Handles local accounts, membership decisions, permissions and financial transactions. |
| [HouseholdDatabase](app/src/main/java/com/tfdev/easyfamilykata/storage/HouseholdDatabase.kt) | Defines the SQLite tables and upgrades existing local databases. |
| [AccountSecurity](app/src/main/java/com/tfdev/easyfamilykata/storage/AccountSecurity.kt) | Derives salted password hashes with PBKDF2 and generates random codes. |
| [ReportingMonth](app/src/main/java/com/tfdev/easyfamilykata/utils/ReportingMonth.kt) | Handles month and year changes and calculates spending forecasts. |
| [Budget helper](app/src/main/java/com/tfdev/easyfamilykata/chat) | Interprets supported questions and follow-ups using the signed-in account’s data. |

### Insights and budget helper

- **Charts** show spending against the budget and category limits. The health score averages the percentage left in categories with a positive limit.
- **Forecasts** average recorded spending over the selected month and the previous two months. Months with no entries are skipped. A partially recorded month can lower the estimate.
- **Helper** answers questions such as “What did I spend on Food?” followed by “What about last month?” It uses local rules and calculations. It does not send chat messages to a language model.

## Privacy and recovery

> [!IMPORTANT]
> Keep the **recovery code** private. Share only the **family code** with someone joining the household. Use **Forgot password?** with the saved recovery code to reset a password. Each successful reset replaces that code.

- Email identifies an account locally. There is no email verification, email reset, import from the previous online service or cross-device synchronization.
- Sessions persist across restarts. Log out before handing the phone to another person.
- The database lives in Android app-private storage without a separate database encryption layer. Android backup and device transfer are disabled for the database and preferences.
- Clearing app data or uninstalling deletes the local records. To retain data during an upgrade, use the same application ID and signing key.
- The app has no internet permission. The optional privacy and terms links open in an external browser.

## Tests

Run the checks from the project root with JDK 21. On macOS or Linux, replace `.\gradlew.bat` with `./gradlew`.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:compileReleaseKotlin
.\gradlew.bat :app:lintDebug
```

To run the Android tests, start a disposable emulator with no saved session and enable airplane mode. In Android Studio, select that emulator and run the [instrumented test package](app/src/androidTest/java/com/tfdev/easyfamilykata). The tests create synthetic accounts.

| Version 1.2 verification | Result |
| --- | --- |
| [JVM tests](app/src/test/java/com/tfdev/easyfamilykata) and [debug demo tests](app/src/testDebug/java/com/tfdev/easyfamilykata) | 10 passed |
| Android emulator in airplane mode | 8 passed |
| Android lint | 0 errors, 61 warnings, 6 hints |

The tests cover signup and login, single-use recovery codes, database upgrades, approval and rejection, account isolation, monthly allowances, expense totals, year boundaries and forecast calculations.
