# Testing: Ride Creation, Ride Management, and Ride History

Five white-box tests (JUnit) and five black-box tests (Espresso). All ten pass.

- **Date run:** 2026-11-16
- **Device for black-box tests:** Pixel_4 emulator (AVD), Android API 37
- **Test account:** `espresso@usc.edu` / `espresso`, hardcoded in the black-box test class so anyone can run the tests without extra setup.

---

## Part 1: White-box tests (JUnit)

**Folder:** `app/src/test/java/com/example/trojan_rideshare/`
**File:** `RideCreationHistoryWhiteBoxTest.java`

**How to execute (all five):**
- **Android Studio:** right-click `RideCreationHistoryWhiteBoxTest` and choose *Run*.
- **Terminal:**
  ```
  ./gradlew :app:testDebugUnitTest --tests "com.example.trojan_rideshare.RideCreationHistoryWhiteBoxTest"
  ```
- **With the coverage report:**
  ```
  ./gradlew :app:testDebugUnitTest --tests "com.example.trojan_rideshare.RideCreationHistoryWhiteBoxTest" :app:createDebugUnitTestCoverageReport
  ```
  The report is written to `app/build/reports/coverage/test/debug/index.html`.

These tests need no emulator, network, or Firebase.

### W1. `parseCostAcceptsOnlyDollarFormats`

**i. Location:** `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java`, test `parseCostAcceptsOnlyDollarFormats`

**ii. Description:** Tests `RideManager.parseCost`, which the Create Ride screen uses to read the expected cost. The test drives both outcomes of the method's two decisions: the `null` check, and the regex `\d+(\.\d{0,2})?|\.\d{1,2}`.

| Input | Expected | Path through the code |
|---|---|---|
| `"12.50"` | 12.5 | regex matches the first form (digits, optional decimals) |
| `".5"` | 0.5 | regex matches the second form (leading dot) |
| `"1.234"` | -1 | regex fails: more than 2 decimals |
| `"-5"` | -1 | regex fails: sign not allowed |
| `"abc"` | -1 | regex fails: not a number |
| `""` | -1 | regex fails: empty |
| `null` | -1 | `null` check is true |

**iii. Result:** Passed.

**iv. Bug found:** None.

### W2. `capacityStatusIsFullAtMaxAndNAWhenFinished`

**i. Location:** `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java`, test `capacityStatusIsFullAtMaxAndNAWhenFinished`

**ii. Description:** Tests `Ride.computeCapacityStatus()`, which runs in the `Ride` constructor every time a ride is created or changed. The test covers every path:

| Ride | Expected | Path through the code |
|---|---|---|
| ON_TIME, 2 of 3 riders | `OPEN` | not finished, and `numOfRiders >= maxRiders` is false |
| DELAYED, 3 of 3 riders | `FULL` | not finished, and `>=` is true at the boundary (the organizer counts as a rider) |
| COMPLETED, 3 of 3 riders | `N_A` | first operand of the finished check is true |
| CANCELLED, 3 of 3 riders | `N_A` | second operand of the finished check is true |

The last two rides are full on purpose. They show that the finished check runs before the capacity check.

**iii. Result:** Passed.

**iv. Bug found:** None.

### W3. `displayInfoUsesNicknameFallbackAndOptionalNote`

**i. Location:** `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java`, test `displayInfoUsesNicknameFallbackAndOptionalNote`

**ii. Description:** Tests `Ride.getDisplayInfo()`, the ride details text shown in the ride management dialog on the My Rides screen. It covers two decisions:
- **Organizer name:** an organizer with nickname `"Tommy"` is shown as "Organizer: Tommy". Organizers with an empty or `null` nickname are shown by their full name, "Tommy Trojan".
- **Note line:** the "Note:" line appears for the note `"Bring bags"` and is left out when the note is `""` or `null`.

It also checks that the per-person cost is the total divided by max riders: $40 for 3 riders shows "$40.00 total, $13.33 per person".

**iii. Result:** Passed. Coverage showed that 2 of the 8 branches in this method cannot be reached; see Part 3.

**iv. Bug found:** No functional bug. The test exposed dead code: the nickname fallback in `getDisplayInfo` never runs, because the `User` constructors already replace a `null` or empty nickname with the full name. The output is still correct. This was left as is, since removing it would change code outside the tested features.

### W4. `monthlySummaryCountsOnlyActiveRidesInSelectedMonth`

**i. Location:** `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java`, test `monthlySummaryCountsOnlyActiveRidesInSelectedMonth`

**ii. Description:** Tests `MonthlySummary.of`, the monthly summary on the Ride History screen, for November 2026 for user `me`. It builds one ride for each `continue` branch, plus one for each side of the organizer check:

| Ride | Expected | Path through the code |
|---|---|---|
| ON_TIME, Nov 2026, organized by `me` | counted as organized | `isOrganizer` is true |
| DELAYED, Nov 2026, organized by someone else | counted as joined | `isOrganizer` is false |
| CANCELLED, Nov 2026 | skipped | cancelled check |
| no departure time | skipped | `departure == null` check |
| Oct 2026 | skipped | month check |
| Nov 2025 | skipped | year check |

The test expects organized = 1, joined = 1, completed = 0, cost = $0.00, and `hasActivity()` true. It then asks for December 2026, which has no rides, and expects `hasActivity()` false.

**iii. Result:** Passed.

**iv. Bug found:** None.

### W5. `monthlySummaryAssignsCostOnlyForCompletedRides`

**i. Location:** `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java`, test `monthlySummaryAssignsCostOnlyForCompletedRides`

**ii. Description:** Tests the cost branches of `MonthlySummary.of` and `assignedCost` with four November 2026 rides:

| Ride | Cost added | Path through the code |
|---|---|---|
| COMPLETED, organized by `me`, organizer share $7.125 | $7.13 | organizer branch reads `organizerShares`; 712.5 cents rounds up to 713 |
| COMPLETED, joined, expense of $5.50 | $5.50 | rider branch with an `Expense` |
| COMPLETED, joined, no expense | $0.00 | rider branch with no expense (the cost hasn't been split) |
| ON_TIME, joined, expense of $50.00 | nothing | not completed, so the cost is not counted |

The test expects completed = 3, organized = 1, joined = 3, and a total cost of $12.63.

**iii. Result:** Passed.

**iv. Bug found:** None.

---

## Part 2: Black-box tests (Espresso)

**Folder:** `app/src/androidTest/java/com/example/trojan_rideshare/`
**File:** `RideCreationHistoryBlackBoxTest.java`

**How to execute (all five):**
1. Start an emulator or connect a device.
2. Turn off animations in Developer Options: window, transition and animator scale all set to Off.
3. Make sure `local.properties` contains a `MAPBOX_TOKEN` (needed for B3, which looks up "USC" and "LAX"). The test account is built into the test class.
4. Run the tests:
   - **Android Studio:** right-click `RideCreationHistoryBlackBoxTest` and choose *Run*.
   - **Terminal:**
     ```
     ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.trojan_rideshare.RideCreationHistoryBlackBoxTest
     ```

Before the first test, the class logs in once as the test account (`@BeforeClass`). The tests run in name order (`@FixMethodOrder(NAME_ASCENDING)`), because B4 cancels the ride that B3 posts. Run the whole class, not B4 alone.

**How the test cases were generated:** The inputs come from the requirements, not the code, using equivalence partitioning and boundary-value analysis. The rules used:
- title, origin and destination are required
- max riders is between 2 and 6
- the expected cost is greater than $0, with at most 2 decimals
- only the organizer can manage (edit, change status, cancel) a ride
- the history filter radius must be a valid number

Each test picks one representative or boundary value from a partition.

### B1. `b1_emptyFormShowsRequiredFieldErrors`

**i. Location:** `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java`, test `b1_emptyFormShowsRequiredFieldErrors`

**ii. Description:** Opens Create Ride and taps **Post** without filling in anything. The test checks that:
- the title field shows "Please enter a title"
- origin shows "Please enter a valid origin."
- destination shows "Please enter a valid destination."
- the screen stays open (no ride is posted)

**iii. Rationale:** An empty value is the "missing" partition for each required field. Leaving all three empty in one submission checks that every required-field rule fires on its own, not only the first one. The departure date/time defaults to tomorrow at noon, so it is valid and doesn't affect the result.

**iv. Bug found:** None. Result: passed.

### B2. `b2_outOfRangeRidersAndBadCostAreRejected`

**i. Location:** `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java`, test `b2_outOfRangeRidersAndBadCostAreRejected`

**ii. Description:** Fills in a valid title ("Bad numbers ride"), origin "USC" and destination "LAX". It then enters **7** for max riders and **12.345** for the cost, and taps **Post**. The test checks that:
- max riders shows "Riders must be between 2 and 6"
- cost shows "Please enter a cost greater than $0 with up to 2 decimals"
- the title field shows no error
- the screen stays open

**iii. Rationale:**
- `7` is the boundary value just above the maximum of 6 riders, the first invalid value on that side.
- `12.345` is positive, so it passes the "> $0" rule and fails only the "at most 2 decimals" rule. That isolates the decimal rule.
- The valid title proves that valid fields don't receive errors.

**iv. Bug found:** None. Result: passed.

### B3. `b3_validRidePostsAndAppearsInUpcoming`

**i. Location:** `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java`, test `b3_validRidePostsAndAppearsInUpcoming`

**ii. Description:** Fills in a valid ride:
- title "Espresso ride <timestamp>"
- origin "USC" and destination "LAX"
- max riders **2**
- cost **25.50**
- the default departure, tomorrow at 12:00 PM

The test taps **Post** and waits up to 30 seconds for the screen to close, which happens when the ride saves. It then opens My Rides and waits for the ride's title to appear in the **Upcoming** list.

**iii. Rationale:**
- This is the all-valid partition. `2` is the lower boundary for riders, and `25.50` has exactly the maximum of 2 decimals.
- "USC" and "LAX" are real places that Mapbox can look up.
- The timestamp in the title makes each run's ride unique, so a ride left over from an earlier run can't make the test pass by mistake.
- The test checks the ride from the user's side (it shows up in My Rides) instead of reading the database.

**iv. Bug found:** None. Result: passed. This test writes a real ride to Firestore; B4 cancels it.

### B4. `b4_organizerCanCancelRideFromHistory`

**i. Location:** `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java`, test `b4_organizerCanCancelRideFromHistory`

**ii. Description:** Opens My Rides and taps the ride that B3 posted. The test checks that the ride actions dialog shows the organizer-only **Edit Ride** and **Change Status** buttons. It then taps **Cancel Ride**, confirms with **Yes**, and waits for the ride to appear in the past rides list with a status starting with "Cancelled".

**iii. Rationale:** The test account organized this ride, so this is the "organizer" partition for ride management, and the organizer-only actions should appear. Cancelled is a final status, so cancelling should move the ride from Upcoming to History. That one test covers both management and history. It also cleans up the ride B3 created.

**iv. Bug found:** None. Result: passed.

### B5. `b5_invalidRadiusShowsFilterError`

**i. Location:** `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java`, test `b5_invalidRadiusShowsFilterError`

**ii. Description:** Opens My Rides, types **abc** into the history filter's radius field, and taps **Search**. The test checks that the radius field shows "Please enter a valid filter option."

**iii. Rationale:** Non-numeric text is the invalid partition for the radius input, separate from the valid partition (positive numbers) and the "zero or negative" partition. It is the clearest invalid input a user might type.

**iv. Bug found:** None. Result: passed.

### Results summary

The class was run twice in a row with the same outcome.

| Test | Result | Time (run 1 / run 2) |
|---|---|---|
| B1 | Pass | 1.34 s / 1.52 s |
| B2 | Pass | 1.40 s / 1.32 s |
| B3 | Pass | 4.28 s / 4.15 s |
| B4 | Pass | 3.30 s / 2.46 s |
| B5 | Pass | 1.18 s / 1.37 s |

### Problems found while setting up the black-box tests

These are test-setup problems, not app bugs. They are recorded here because they had to be fixed before the tests could run.

1. **Espresso didn't work on the API 37 emulator.**
   - **Problem:** every test crashed with `NoSuchMethodException: android.hardware.input.InputManager.getInstance`. Espresso 3.5.1, the project's original version, calls an Android method that newer Android versions removed. Version 3.6.1 had the same problem.
   - **Fixed:** yes.
   - **How:** in `gradle/libs.versions.toml`, upgraded Espresso to 3.7.0 and `androidx.test.ext:junit` to 1.3.0.
2. **Espresso's `scrollTo()` failed.**
   - **Problem:** on this emulator, `scrollTo()` reported "view is not displayed" even though the screen was showing correctly; I confirmed this with screenshots. `isDisplayed()` and `click()` worked normally.
   - **Fixed:** yes, with a workaround.
   - **How:** the test file has a small helper, `scrollIntoView()`, that scrolls the screen's `ScrollView` directly. No app code was changed.

---

## Part 3: White-box coverage criteria and coverage achieved

### Criterion: branch (decision) coverage

- Each decision in the methods under test (`if`, `?:`, the loop's `continue` checks, and each operand of `&&` / `||`) was made both true and false at least once.
- The inputs were chosen by reading each method and listing its branches. The tables in Part 1 show which input covers which branch.
- Statement (line) coverage is reported as well.
- Coverage was measured with **JaCoCo**: `enableUnitTestCoverage = true` on the debug build type in `app/build.gradle.kts`, and the report task `createDebugUnitTestCoverageReport`.

### Coverage achieved (only the five tests in `RideCreationHistoryWhiteBoxTest`)

| Method under test | Branches | Lines |
|---|---|---|
| `RideManager.parseCost` | 4 / 4 (100%) | 3 / 3 (100%) |
| `Ride.computeCapacityStatus` | 6 / 6 (100%) | 3 / 3 (100%) |
| `Ride.getDisplayInfo` | 6 / 8 (75%) | 18 / 18 (100%) |
| `MonthlySummary.of` | 14 / 14 (100%) | 21 / 21 (100%) |
| `MonthlySummary.assignedCost` | 4 / 4 (100%) | 4 / 4 (100%) |
| `MonthlySummary.hasActivity` | 2 / 2 (100%) | 1 / 1 (100%) |
| **Total, targeted methods** | **36 / 38 (94.7%)** | **50 / 50 (100%)** |

- **The two missed branches** are in `getDisplayInfo`: the `getNickname() == null` and `getNickname().isEmpty()` cases. They cannot be reached, because every `User` constructor and nickname setter replaces a `null` or empty nickname with the full name before `Ride` sees it (see W3). **Branch coverage of the reachable branches is 36 / 36 (100%).**

### Class-level numbers, for context

- **`MonthlySummary`:** 20 / 20 branches and 36 / 36 lines (100% of both).
- **`Ride`:** 12 / 14 branches and 41 / 49 lines. The uncovered lines are simple getters, plus the two unreachable branches above.
- **`RideManager`:** 4 / 112 branches.
  - Most of `RideManager` (`createRide`, `editRide`, `cancelRide`, `updateRideStatus`, `leaveRide`, and the Firestore mapping) calls Firebase directly. Without a mocking library it can't run in a plain JUnit test, so it is out of scope for white-box testing here.
  - Those paths are exercised end to end by black-box tests B3 and B4.
  - The project's earlier `RideManagerTest` (not one of these five) separately covers `checkStatusChange` and `checkCanLeave`.

---

## Changes made to support testing

| File | Change |
|---|---|
| `app/src/test/java/com/example/trojan_rideshare/RideCreationHistoryWhiteBoxTest.java` | New: white-box tests W1–W5 |
| `app/src/androidTest/java/com/example/trojan_rideshare/RideCreationHistoryBlackBoxTest.java` | New: black-box tests B1–B5 |
| `app/build.gradle.kts` | Turned on JaCoCo unit-test coverage for debug builds |
| `gradle/libs.versions.toml` | Espresso 3.5.1 → 3.7.0 and ext-junit 1.1.5 → 1.3.0 (needed for API 37) |

No app (production) code was changed.
