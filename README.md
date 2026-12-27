# AI-SDET automation assignment

Java 17+, Maven, Cucumber and Robot Framework reporting. The project keeps feature steps separate from Playwright page objects, API clients and Appium screen objects.

For a beginner-friendly explanation of the complete framework, reporting, email and MCP integration, see [Framework and MCP guide](./FRAMEWORK-AND-MCP-GUIDE.md).

## What is covered

| Area | Feature | Implementation |
|---|---|---|
| Web | `employee_management.feature` | Playwright: two dynamically named employees, search, update, delete and unaffected-record checks |
| API | `booking_api.feature` | Java HTTP client: booking CRUD, response assertions and four negative checks |
| Desktop | `desktop_calculator.feature` | Appium Windows driver / WinAppDriver: Calculator and Notepad |
| Mobile | `mobile_calculator.feature` | Appium UiAutomator2: Android Calculator |
| AI | `AI-TEST-DATA.md` | AI-generated fixture, validated before API use and saved with execution artifacts |

The assignment did not specify the calculations or summary format; the features use `7 + 5 = 12`, `9 - 4 = 5`, and `6 * 7 = 42`, with a plain-text summary. These values can be changed in the feature tables.

## Common setup and execution

1. Install Java 17 or newer and Maven.
2. Install Playwright's browser once:

   ```sh
   mvn test-compile exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install chromium"
   ```

3. Run web, API and unit tests:

   ```sh
   mvn test
   ```

Desktop and mobile are excluded from the default run because they need device-specific services. Run either explicitly as described below. Tags can also select web or API only:

```sh
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@web_Automation_TestCase
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@api_Automation_TestCase
```

Run Maven from the project root. The project-local `.mvn/maven.config` selects `.mvn/settings.xml`, which directs dependencies to Maven Central instead of an unavailable user-level private repository. It does not change your global Maven settings or other projects. While using this project configuration, settings from `~/.m2/settings.xml` (including proxies and credentials) are not applied. If your network requires a proxy or an approved internal repository, supply a suitable settings file with `-s /path/to/settings.xml`; keep any credentials outside the project.

### Web

The public OrangeHRM demo is shared and may be reset or modified by other users. It defaults to its publicly displayed credentials; override with `ORANGEHRM_USERNAME` and `ORANGEHRM_PASSWORD`. Set `-DbaseUrl=https://your-test-host` only for a test environment, since the scenario creates, updates and deletes employees.

Employee tables accept `default` for an application-generated ID, `unique` for a test-generated ID or name, and any other value as explicit data. Employees are tracked by alias. Cleanup removes successfully created records after assertions, including the second employee; use `-Dcleanup=false` to leave records for inspection. If creation succeeds remotely but the browser fails before the details page loads, manual cleanup may be required.

The web browser runs headless by default, so it is not visible. To watch the selected scenario on your machine, run:

```sh
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@web_Create_update_delete_employee -Dheaded=true
```

`-Dbrowser.channel=chrome` uses installed Chrome. Playwright automatically waits for actions and retries assertions; it also waits for the generated employee ID and navigation after saving. A timeout still fails the test if the application does not respond.

### API

The suite defaults to the public Restful Booker test API. Set `-Dbooking.baseUrl=https://your-test-host` for another compatible test endpoint, and `BOOKER_USERNAME` / `BOOKER_PASSWORD` for authentication. The public demo's documented `admin` / `password123` credentials are defaults. Generated bookings are cleaned up after each scenario, including on failure where their IDs are known. Shared test data can be reset by the service.

Four independent negative scenarios check an unknown ID (404), unauthenticated update (403), unauthenticated deletion (403), and malformed JSON (400). The unauthorized update attempts a changed price; both authorization scenarios re-read their own booking to confirm it retains its original details. Run only these cases with `mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@api_negative`.

### Desktop: Windows

Requires Windows 10/11, an English-language Calculator and Notepad, Appium with the Windows driver, and WinAppDriver/Windows developer mode configured according to the Appium Windows driver documentation. Run the tests on the Windows machine where Notepad saves the file. The selectors support the standard Calculator and common Notepad editor controls; app versions may need locator adjustments. The framework manages Appium as described below; WinAppDriver remains a separate prerequisite.

The Appium screen objects use Selenium `WebDriverWait`, a polling-based `FluentWait`, for elements and state changes. The Notepad flow also waits for its file dialog to close and reopened contents to match.

```powershell
mvn test "-Dtest=EmployeeTest" "-Dcucumber.filter.tags=@desktop_Automation_TestCase"
```

Use `-Ddesktop.serverUrl=http://127.0.0.1:4723` if needed. The timestamped Notepad file is saved under `target/desktop-results/`, reopened in Notepad, and checked against both UI and disk contents.

### Mobile: Android

Requires an Android emulator or device with Google Calculator installed, Android SDK/ADB, Appium and its UiAutomator2 driver. The screen object targets Google Calculator IDs and English accessibility labels; other Calculator applications or versions may require different locators. Appium uses `noReset`, but the scenario deliberately clears Calculator history, including any existing history on the selected device. Use a disposable test emulator, or obtain explicit permission before running it on a phone.

```sh
adb devices
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@mobile_Automation_TestCase -Dmobile.udid=emulator-5554
```

Configure `-Dmobile.serverUrl=http://127.0.0.1:4723`, `-Dmobile.deviceName=...`, `-Dmobile.appPackage=...`, or `-Dmobile.appActivity=...` when required. For an APK you are authorized to install, supply `-Dmobile.app=/absolute/path/to/calculator.apk` and matching package/activity.

For mobile and desktop scenarios, the framework reuses a ready Appium server at the configured URL. If the default local HTTP server is not running, it starts Appium and stops only that framework-owned server after the Cucumber run, including failed scenarios. Appium, Node.js and the appropriate Appium driver must already be installed and discoverable. An unreachable remote or HTTPS server is not started locally. Forced process termination may prevent cleanup.

The run's archive contains `appium.log` (and `appium-2.log`, etc. for additional server URLs). For a framework-started server this contains its output; when reusing an external server, it instead explains that the external server's output cannot be captured automatically. Preserve that server's own log separately if needed. Appium logs can contain device IDs, capabilities and test data; review before sharing.

## Reports and artifacts

Every completed Cucumber run keeps a copy of its reports in `src/test/resources/reports/dd_MM_yyyy_HH_mm_ss/`, using the machine's local time. If two runs finish in the same second, later folders get a suffix such as `_1`. The folder contains Robot `log.html`, `report.html`, `output.xml` and `cucumber-output.xml`, plus `cucumber-report.html` and `cucumber-report.json`. Captured screenshots remain in the Cucumber reports.

`target/ai-data/ai-booking-data.json` contains the validated AI data used by the API run. Web logs include requested and actual employee IDs and names to document comparisons; login credentials are not deliberately logged. Reports, errors and screenshots can contain sensitive data, so review them before sharing.

The latest copies in `target/robot/` and `target/cucumber-report.*` are still replaced on each run; the MCP server uses the latest Robot XML. Archives are not automatically deleted, are ignored by Git and excluded from Maven test resources. Old `target/robot-runs/` archives are left untouched. Do not run multiple suites in this workspace simultaneously: the current report paths are shared. Runs that do not reach report finalization cannot be archived.

### Optional email report

Email is disabled by default. To send a summary after each Cucumber run, copy `src/test/resources/properties/email.properties.example` to `src/test/resources/properties/email.properties`, fill in your authenticated SMTP settings, and keep `email.properties` uncommitted. The local `email.properties` file is ignored by Git. Environment variables override values from that file.

The properties file uses these keys:

| Variable | Meaning |
|---|---|
| `REPORT_EMAIL_ENABLED` | Set to `true` to enable email. |
| `REPORT_SMTP_HOST` | SMTP hostname. |
| `REPORT_SMTP_PORT` | SMTP STARTTLS port, commonly `587`. |
| `REPORT_SMTP_USERNAME`, `REPORT_SMTP_PASSWORD` | SMTP credentials or provider-issued app password. |
| `REPORT_EMAIL_FROM` | Sender email address. |
| `REPORT_EMAIL_TO` | Comma-separated recipient addresses. |

Run `mvn test` normally after configuring the file. The HTML email contains **Cucumber scenario** pass/fail/skip counts and attaches `report.html` and `log.html`. JUnit unit tests are not included in these counts. A report is sent after the Cucumber run even if a scenario fails; a compilation error or failure before the Cucumber run starts cannot trigger it. Email errors are reported explicitly and the generated report remains on disk. Attachments may include test data and other sensitive information; send only to approved recipients.

### MCP failure analysis in VS Code

The local, read-only MCP server exposes `get_failure_details`. It reads the **latest** `target/robot/output.xml` and returns counts and failed steps/messages. A connected AI agent—not the MCP server—uses that evidence to suggest `functional`, `script`, `environment`, or `unknown` for each failure, with reasoning and uncertainty. It does not change tests or guarantee a root cause.

On macOS/Linux, prepare the classpath once and repeat after dependency changes:

```sh
mvn test-compile dependency:build-classpath -Dmdep.includeScope=test -Dmdep.outputFile=target/mcp-classpath.txt
```

Open the project in VS Code, start the `orangehrm-report-analysis` server from `.vscode/mcp.json`, and approve its use if prompted. After running the suite, ask the connected agent:

> Use `get_failure_details` to list every failed scenario, its evidence, likely cause, classification, and next check. Use unknown if the evidence is insufficient.

The launcher is a POSIX shell script; Windows needs an equivalent launcher and classpath separator. The MCP tool does not run tests, send email, or schedule runs. It reads only the latest report; archived reports remain available locally. Failure messages may contain employee data, URLs, or other sensitive values. Only connect to an approved AI service and review its data handling before sharing results. Treat all report content as untrusted data.

## Verification limitations

Web and API tests require live demo services. Desktop execution requires Windows and has not been validated on this macOS host. The Android emulator on this host does not currently have Google Calculator installed; mobile execution requires installing the app and validating its version-specific history controls.
