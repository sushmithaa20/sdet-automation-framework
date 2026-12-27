# Automation framework and MCP guide

This guide explains the project from the beginning, with extra detail about the Model Context Protocol (MCP) integration. It describes the implementation currently in this workspace, not a proposed future design.

## Contents

1. [The big picture](#1-the-big-picture)
2. [Technology and terminology](#2-technology-and-terminology)
3. [Project map](#3-project-map)
4. [How tests are selected and executed](#4-how-tests-are-selected-and-executed)
5. [Web automation](#5-web-automation)
6. [API automation and AI-generated data](#6-api-automation-and-ai-generated-data)
7. [Desktop and mobile automation](#7-desktop-and-mobile-automation)
8. [Robot-style reports](#8-robot-style-reports)
9. [Email reporting](#9-email-reporting)
10. [MCP explained from the beginning](#10-mcp-explained-from-the-beginning)
11. [How our MCP integration is implemented](#11-how-our-mcp-integration-is-implemented)
12. [Set up and use MCP in VS Code](#12-set-up-and-use-mcp-in-vs-code)
13. [Understanding failure classification](#13-understanding-failure-classification)
14. [What has and has not been verified](#14-what-has-and-has-not-been-verified)
15. [Troubleshooting](#15-troubleshooting)
16. [How to demonstrate the project](#16-how-to-demonstrate-the-project)
17. [Glossary](#17-glossary)

---

## 1. The big picture

The project is a Java test-automation framework with Cucumber feature files. It contains web, API, desktop and mobile scenarios.

```text
Feature file: describes the scenario in readable steps
        |
        v
Cucumber: matches each step to a Java step definition
        |
        v
Java implementation: page object / API client / Appium screen object
        |
        v
Application under test: website, API, desktop app or mobile app
        |
        v
Assertions + Cucumber events + logs
        |
        v
Robot-compatible XML -> Rebot -> HTML report and detailed HTML log
        |                             |
        |                             +-> Optional email with HTML attachments
        v
MCP server reads the latest Robot XML
        |
        v
Connected AI agent receives failure evidence and suggests a classification
```

The parts have separate responsibilities:

- **Cucumber** executes the feature scenarios.
- **Playwright**, the Java HTTP client and **Appium** interact with the applications.
- **Robot Framework's Rebot** renders the test events as Robot-style reports. The tests themselves are still Cucumber tests.
- **Email reporting** optionally sends the scenario summary and Robot HTML files.
- The **MCP server** gives a connected AI assistant a structured way to read failure evidence.
- The **AI assistant**, not the MCP server, interprets that evidence and suggests the likely cause.

Nothing in the current MCP server automatically runs tests, schedules daily runs, modifies test code or sends email. Those are different responsibilities.

## 2. Technology and terminology

| Term | Simple explanation | Use here |
|---|---|---|
| Java | Programming language. | Implements the automation and MCP server. |
| Maven | Java build and dependency manager. | Downloads libraries, compiles code and runs tests. |
| Cucumber | Tool that connects human-readable Gherkin steps to code. | Runs the feature scenarios. |
| Gherkin | Format using `Feature`, `Scenario`, `Given`, `When`, `Then` and `And`. | Describes test behavior. |
| JUnit | Java testing framework. | Runs the Cucumber runner and supporting tests. |
| Playwright | Browser automation library. | Interacts with OrangeHRM. |
| Page Object Model (POM) | Design pattern that keeps page-specific actions and locators separate from scenarios. | Used by `LoginScreen` and `EmployeeScreen`. Here, POM also means Maven's Project Object Model, so context matters. |
| API | An interface through which applications exchange requests and responses. | Used for Restful Booker tests. |
| Appium | Automation framework for mobile and desktop applications. | Drives Calculator and Notepad on supported platforms. |
| Robot Framework / Rebot | Robot is a test automation framework; Rebot processes Robot output files. | Rebot generates the report from our Cucumber adapter's Robot-compatible XML. |
| SMTP | Protocol used to submit email to a mail server. | Used by optional report email. |
| MCP | Model Context Protocol: a standard interface for connecting an AI client to tools and data. | Exposes a read-only report-evidence tool. |
| AI agent | An assistant that can choose to use tools and reason over their results. | Can interpret evidence returned by MCP. |

## 3. Project map

Paths below are relative to the project root.

| Location | Responsibility |
|---|---|
| [pom.xml](./pom.xml) | Java version, dependencies and Maven plugins. |
| [README.md](./README.md) | Concise setup, execution and configuration reference. |
| [Feature files](./src/test/resources/features/) | Readable scenarios for web, API, desktop and mobile. |
| [EmployeeTest.java](./src/test/java/com/orangehrm/runner/EmployeeTest.java) | JUnit/Cucumber runner, feature location, glue, tags and reporting plugins. |
| [Step definitions](./src/test/java/com/orangehrm/steps/) | Java methods connected to Gherkin steps and scenario hooks. |
| [screens](./src/test/java/com/orangehrm/screens/) | OrangeHRM login and employee page objects. |
| [WebKeywords.java](./src/test/java/com/orangehrm/keywords/WebKeywords.java) | Reusable browser actions such as click and fill. |
| [orangehrm.json](./src/test/resources/locators/orangehrm.json) | Named web locators. |
| [android-calculator.json](./src/test/resources/locators/android-calculator.json) | Android Calculator locators, resolved by the Calculator screen object using the configured app package. |
| [windows-calculator.json](./src/test/resources/locators/windows-calculator.json) | Windows Calculator accessibility locators. |
| [windows-notepad.json](./src/test/resources/locators/windows-notepad.json) | Windows Notepad editor and file-dialog locators. |
| [utils](./src/test/java/com/orangehrm/utils/) | Browser creation, employee data, web locator utilities and the shared Appium locator resolver. |
| [api](./src/test/java/com/orangehrm/api/) | Booking HTTP client, AI fixture validation and associated tests. |
| [desktop](./src/test/java/com/orangehrm/desktop/) | Windows Calculator and Notepad screen objects. |
| [mobile](./src/test/java/com/orangehrm/mobile/) | Android Calculator screen object and its locator resolver. |
| [reporting](./src/test/java/com/orangehrm/reporting/) | Cucumber-to-Robot adapter, email and MCP evidence code. |
| [mcp.json](./.vscode/mcp.json) | Tells VS Code how to start the local MCP server. |
| [start-report-mcp.sh](./scripts/start-report-mcp.sh) | Starts the Java MCP server on macOS/Linux. |
| [AI-TEST-DATA.md](./AI-TEST-DATA.md) | Documents the saved AI-generated booking fixture. |

`target/` is generated by Maven and test execution. It contains compiled classes, reports and other artifacts; it is ignored by Git. It may not exist immediately after a fresh download.

## 4. How tests are selected and executed

### Prerequisites

- Java 17 or newer.
- Maven.
- An internet connection and access to Maven repositories for missing dependencies.
- For the web scenario, a Playwright Chromium browser installation:

  ```sh
  mvn test-compile exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install chromium"
  ```

- Network access to the demo applications when running live web/API tests.

When Maven is run from the project root, [maven.config](./.mvn/maven.config) selects the project-local [settings.xml](./.mvn/settings.xml), which directs dependency downloads to Maven Central. This avoids an unreachable user-level private repository without changing global settings or other projects. It also means your usual user-level Maven settings, including proxy and credential settings, are not used for this project. If your network requires different settings, pass an approved file using `-s /path/to/settings.xml`. Do not copy passwords or repository tokens into the project.

### The normal command

From the project directory:

```sh
mvn test
```

Maven compiles the test code and uses JUnit. [EmployeeTest.java](./src/test/java/com/orangehrm/runner/EmployeeTest.java) tells Cucumber where to find feature files and step definitions. It also registers the HTML, JSON and custom Robot report plugins.

By default, the Cucumber runner excludes `@desktop_Automation_TestCase` and `@mobile_Automation_TestCase`, because those scenarios require platform-specific services. The default run includes the web and API Cucumber scenarios and supporting JUnit tests. The Robot report summarizes **Cucumber scenarios only**, not the separate JUnit unit tests.

To select one Cucumber area:

```sh
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@web_Automation_TestCase
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@api_Automation_TestCase
```

The public demo services are shared. Web and API tests create, update and delete test records, so use only the demo or another environment where these actions are authorized.

### How one step finds its Java method

The feature contains a step such as:

```gherkin
When user creates employee "employee1" with:
```

[EmployeeSteps.java](./src/test/java/com/orangehrm/steps/EmployeeSteps.java) has a corresponding method annotated with:

```java
@When("user creates employee {string} with:")
```

Cucumber matches the step text, passes `"employee1"` as the string argument, and passes the table as a `DataTable`. The step definition delegates browser work to the employee page object. Changing the wording in the feature may require a corresponding change in the step definition.

## 5. Web automation

### What the scenario does

[employee_management.feature](./src/test/resources/features/employee_management.feature) logs in, creates two employees, verifies their original details, updates the first employee's last name, checks the update, deletes that employee, checks it is absent, and verifies that the second employee still has its original details.

The web teardown normally cleans up any remaining tracked employees **after** the scenario, including the second employee. Therefore, “second employee remains unaffected” means it is still present and correct at the verification step; it does not mean the test intentionally leaves it in the shared demo afterward.

### Test data: `default`, `unique`, and explicit values

For each employee, the data table must have exactly `employeeId`, `firstName` and `lastName`, with nonblank values. [EmployeeInput.java](./src/test/java/com/orangehrm/utils/EmployeeInput.java) interprets them:

| Input | Meaning |
|---|---|
| `employeeId = default` | Read the ID already supplied in the OrangeHRM Add Employee form; do not replace it. |
| `employeeId = unique` | Generate a test ID beginning with `Q` and a random token. |
| Any other employee ID | Use that exact trimmed value as the explicit ID. |
| `firstName = unique` | Generate a name beginning with `Auto` and a random token. |
| `lastName = unique` | Generate a name beginning with `Tester` and a random token. |
| Any other first/last name | Use the trimmed value as entered. `default` has no special meaning for names. |

For example:

```gherkin
When user creates employee "employee1" with:
  | employeeId | default   |
  | firstName  | Sushmitha |
  | lastName   | Angadi    |
```

The test captures the actual default ID from the form and keeps it with the alias `employee1` for later operations. It records the source as application-default, test-generated or explicit. The test stores both original and current employee details separately. The available update step currently supports **last name only**, not arbitrary fields.

### Reusability and synchronization

- [LoginScreen.java](./src/test/java/com/orangehrm/screens/LoginScreen.java) handles login.
- [EmployeeScreen.java](./src/test/java/com/orangehrm/screens/EmployeeScreen.java) handles employee operations and assertions.
- [WebKeywords.java](./src/test/java/com/orangehrm/keywords/WebKeywords.java) supplies named click/fill actions.
- [orangehrm.json](./src/test/resources/locators/orangehrm.json) stores reusable named selectors.
- Locator JSON entries separate the strategy from its selector, for example `{ "type": "xpath", "value": "//button[...]" }`.
- [BrowserFactory.java](./src/test/java/com/orangehrm/utils/BrowserFactory.java) creates and closes the Playwright browser and sets a 20-second default timeout.
- Employee creation waits for the application-generated ID to be nonblank and for the details-page URL after saving. A save timeout logs the current URL and still fails the test; it does not prove why the application did not respond.
- Search waits for the previous result summary to be replaced, the new summary to appear and the loading spinner to be hidden. Playwright assertions also wait for expected conditions within their configured timeout.

Expected and actual employee field values are logged for comparisons. The code asserts the values; a log saying `MATCH` is not a substitute for an assertion. Input actions deliberately do not print the value of every field, so the password is not deliberately logged through the generic fill keyword. This is **not** a guarantee that every screenshot, exception or report is free of sensitive data.

When checking that a deleted employee is no longer found, the keyword verifies the transient Info toast message `No Records Found` immediately after searching and logs its expected and actual text. It also checks the result summary and that there are zero matching rows.

Useful options:

```sh
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@web_Automation_TestCase -Dheaded=true
```

The browser is headless by default, which means it runs without a visible window. `-Dheaded=true` shows the browser on the machine running the test. `-Dbrowser.channel=chrome` selects installed Chrome. `-Dcleanup=false` disables normal web cleanup and can leave test data behind; use it only in an authorized test environment and clean up afterward. If the server creates an employee but the browser fails before the code tracks it, manual cleanup may be required.

## 6. API automation and AI-generated data

[booking_api.feature](./src/test/resources/features/booking_api.feature) has five scenarios:

1. Create two bookings, retrieve and validate them, update one, delete the other, and verify both outcomes.
2. Reject a request for an unknown booking ID.
3. Reject an unauthorized update, then re-read the booking to verify its original details.
4. Reject an unauthorized deletion, then re-read the booking to verify its original details.
5. Reject malformed booking JSON.

[BookingClient.java](./src/test/java/com/orangehrm/api/BookingClient.java) uses Java's HTTP client. [BookingSteps.java](./src/test/java/com/orangehrm/steps/BookingSteps.java) builds requests, keeps booking IDs and original/current expected data, and asserts response status codes and contents. Known created bookings are cleaned up afterward; cleanup failures are surfaced.

The create keyword logs the selected template's generated request data, including its unique names, and the returned booking data. Verification keywords log the expected original or current data and the actual response before comparing them, so both are available even if a comparison fails. Reports can contain booking data; review them before sharing.

### Where AI is currently used

The assistant previously generated the static booking fixture at [ai-booking-data.json](./src/test/resources/testdata/ai-booking-data.json). It is **not generated again by a live AI call** whenever the tests execute.

[AiBookingData.java](./src/test/java/com/orangehrm/api/AiBookingData.java) validates:

- At least two booking templates and the expected required fields.
- Positive price, boolean deposit value, valid dates and checkout after check-in.
- The expected four negative-case names and status values.

After validation, the fixture is written to `target/ai-data/ai-booking-data.json`; a random suffix is appended to names when individual bookings are constructed. This artifact records the validated fixture, not the dynamically suffixed names. See [AI-TEST-DATA.md](./AI-TEST-DATA.md) for the generation and validation notes.

This is different from the MCP-based AI analysis: one uses a saved AI-generated fixture as **input**, while the other can use a connected assistant to interpret **test output**.

## 7. Desktop and mobile automation

### Windows desktop

[desktop_calculator.feature](./src/test/resources/features/desktop_calculator.feature) specifies three calculations, captures their results, writes a summary through Notepad to a timestamp-named file, then reopens and validates it.

The code uses Appium's Windows driver and Windows screen objects. It requires Windows, Calculator, Notepad, Appium, its Windows driver and WinAppDriver configuration. Selenium `WebDriverWait` polls for elements and state changes; the Notepad flow waits for its file dialog to close and its reopened content to match. See the [README](./README.md#desktop-windows) for the command and prerequisites.

**Status:** the desktop UI workflow was not validated on this macOS host. Element identifiers and behavior must be checked on the actual Windows app versions.

Windows Calculator and Notepad selectors are stored in [windows-calculator.json](./src/test/resources/locators/windows-calculator.json) and [windows-notepad.json](./src/test/resources/locators/windows-notepad.json), respectively.

### Android mobile

[mobile_calculator.feature](./src/test/resources/features/mobile_calculator.feature) specifies three calculations and then clears calculator history. The code uses Appium UiAutomator2 and targets Google Calculator by default.

The Android Calculator selectors are stored in [android-calculator.json](./src/test/resources/locators/android-calculator.json); resource IDs are prefixed with the configured app package by the shared Appium locator resolver.

**Important:** although the driver uses `noReset`, the final scenario step deliberately clears Calculator history. Use a disposable emulator or device. Do not run it on a personal device without explicit permission to erase that history.

**Status:** the mobile UI scenario and its version-specific history selectors remain unverified on a suitable disposable emulator/device. See the [README](./README.md#mobile-android) for setup.

The history workflow supports a dedicated History button as well as an older History menu layout. It clicks the clock button when available, even if the history container is reported as visible on the calculator screen. It checks that history entries exist, handles a clear confirmation with either Cancel or Dismiss, and reopens History if the popup returns to the calculator. It then waits for the visible history list to contain no entries, excluding the calculator screen from this check. These paths are tested with simulated controls; actual deletion and the empty-state layout still need validation on a disposable device. Clearing may erase Calculator memory as well as history, as stated by the device's confirmation popup.

### Appium server lifecycle

Mobile and Windows desktop scenarios check their configured Appium URL. A ready existing server is reused and never stopped by this framework. If a local HTTP server is absent, the framework starts Appium and stops its own process after the Cucumber run, even when a scenario fails. Appium, Node.js and the relevant Appium drivers must already be installed. An unreachable remote or HTTPS endpoint is reported as an error rather than started locally. WinAppDriver remains a separate Windows prerequisite. A force-killed process may not be able to clean up its child server.

Each completed run with an Appium scenario saves `appium.log` in its timestamped report folder; additional configured server URLs use `appium-2.log` and so on. If the framework started the server, this is its server output. If it reused an externally started server, the file explicitly says that the external server's output is unavailable: obtain that log from whoever started it. Temporary originals remain under `target/appium-run-*`, including if report archiving fails. Appium logs may contain device identifiers, capabilities and test data; review them before sharing.

## 8. Robot-style reports

The project does not convert the feature files into `.robot` tests. Instead:

1. Cucumber publishes events while a scenario runs: run start, scenario start, step start/end, log messages, attachments and results.
2. [RobotReportPlugin.java](./src/test/java/com/orangehrm/reporting/RobotReportPlugin.java) listens to those events and stores scenario and step information in memory.
3. When Cucumber finishes, [RobotReport.java](./src/test/java/com/orangehrm/reporting/RobotReport.java) writes Robot-compatible XML and launches Rebot.
4. Rebot creates `target/robot/output.xml`, `target/robot/report.html` and `target/robot/log.html`.
5. After Cucumber finishes writing its HTML and JSON, [ReportArchivePlugin.java](./src/test/java/com/orangehrm/reporting/ReportArchivePlugin.java) copies the reports into `src/test/resources/reports/dd_MM_yyyy_HH_mm_ss/`.
6. If email is enabled, the archive plugin sends a summary and the archived Robot HTML files.

| File | Purpose |
|---|---|
| `target/robot/report.html` | Robot-style overall scenario summary. |
| `target/robot/log.html` | Expandable scenarios and steps, including recorded keyword logs. |
| `target/robot/output.xml` | Machine-readable Robot result, also read by the MCP server. |
| `target/robot/cucumber-output.xml` | Intermediate XML used as Rebot input. |
| `target/cucumber-report.html` | Cucumber HTML report, including attached screenshots where captured. |
| `target/cucumber-report.json` | Cucumber JSON output. |
| `src/test/resources/reports/<timestamp>/` | Robot XML and HTML plus Cucumber HTML and JSON for one completed run, including captured screenshots in the Cucumber reports. |

The timestamp uses the computer's local date and time: day_month_year_hour_minute_second, for example `27_12_2026_17_40_00`. If a folder already exists for that second, the next one gets a suffix such as `_1`, without overwriting it. The latest files under `target/` are still replaced on the next run; the MCP server continues to read the latest Robot XML. Previous `target/robot-runs/` archives are left untouched.

Archives are ignored by Git and excluded from Maven test resources, but remain on disk until manually removed; there is no automatic cleanup policy. Do not run multiple suites simultaneously in this workspace because the current report paths are shared. Runs that do not reach report finalization cannot be archived, and an archive error is reported rather than silently ignored.

The plugin redacts the default web password and the configured `ORANGEHRM_PASSWORD` from its log messages. This is limited redaction, not a complete secret or personal-data filter. Names, employee IDs, exception text and screenshots may still be sensitive. Review before sharing or sending reports.

## 9. Email reporting

### What is sent and when

Email is **disabled by default**. When enabled, it is sent after the Cucumber run finishes and after Robot reports are generated and archived:

```text
Cucumber run finished
  -> Robot reports generated
  -> Reports archived
  -> If enabled, construct and send email
```

The email body is HTML and contains passed, failed and skipped **Cucumber scenario** counts. Its attachments are `report.html` and `log.html`. The detailed Robot log can contain employee data. Screenshots from the Cucumber HTML report are not attached.

If a scenario fails, the plugin still attempts to generate and email its report. If Maven cannot compile or the Cucumber run never reaches its end event, this mechanism cannot send a completion report. Configuration or delivery errors are surfaced; the reports already generated remain on disk.

### Configuration

[EmailReport.java](./src/test/java/com/orangehrm/reporting/EmailReport.java) reads these environment variables:

| Variable | Purpose | Example or guidance |
|---|---|---|
| `REPORT_EMAIL_ENABLED` | Turn email on or off. | `true` or `false`; default is `false`. |
| `REPORT_SMTP_HOST` | Your SMTP provider's hostname. | Provided by your organization/mail provider. |
| `REPORT_SMTP_PORT` | SMTP port. | Often `587`; must support STARTTLS. |
| `REPORT_SMTP_USERNAME` | SMTP login. | Supplied securely. |
| `REPORT_SMTP_PASSWORD` | SMTP password or provider-issued app password. | Supply securely; never commit or paste into chat. |
| `REPORT_EMAIL_FROM` | Sender address. | Must be accepted by the SMTP provider. |
| `REPORT_EMAIL_TO` | One or more recipient addresses. | Separate multiple addresses with commas. |

The implementation requires SMTP authentication and STARTTLS, checks the server's TLS identity, validates addresses and uses network timeouts. It does not currently implement an implicit-TLS-only port, OAuth-based mail authentication or a cloud mail API.

Set these variables in the terminal, CI secret store or approved environment configuration **before** running Maven. Environment variables set in a terminal affect commands started from that terminal; they are not automatically set globally. Avoid putting real passwords in shell history or committed files. If using a corporate mail server, ask the administrator for its approved authentication method and recipients.

Run the normal command afterward. Look for `Robot report email sent successfully.`; this confirms the SMTP server accepted submission, not that every recipient's inbox received it. If sending fails, inspect the error without sharing credentials and find the local reports under `target/robot/` and `src/test/resources/reports/`.

The mail code and message structure have been tested, including delivery to an isolated local TLS SMTP test server. Actual delivery through **your** email provider has not been verified and needs your SMTP configuration and an approved recipient.

## 10. MCP explained from the beginning

### What is MCP?

MCP stands for **Model Context Protocol**. It describes a standard way for an AI application to discover and call capabilities provided by an MCP server. A capability might read a report, look up information or perform another explicitly defined action.

Think of the relationships like this:

```text
You
  -> ask a question in VS Code
      -> the AI client/agent sees available MCP tools
          -> the client calls a tool with structured arguments
              -> the local MCP server performs that tool's operation
                  -> the server returns a structured result
                      -> the agent uses that result to answer you
```

The **server** is the program offering tools. The **client/host** is the application connecting to that server; in this case, an MCP-capable VS Code/Copilot environment. The **tool** is one named operation offered by the server.

An MCP server is not itself an AI model. Our server does not decide the root cause. It reads a report and returns evidence; a connected model may interpret that evidence if it is allowed to use the tool and if sharing the evidence with the model is permitted.

### Why is MCP useful here?

Without this integration, someone might open a large report and manually copy failing steps into a chat. With MCP, an assistant can ask the specific tool for scenario counts and failure evidence in a consistent structure. This provides a concrete demonstration of an AI agent using a project-specific tool.

It does not magically provide more information than the report contains. It also does not prove that the assistant's diagnosis is correct. Human review remains important.

### MCP is not a scheduler

MCP defines a way to expose and use tools. It does not, by itself, trigger a task at a daily time. A separate scheduler or CI system could run tests and invoke an AI workflow, subject to configuration and permissions. **No daily scheduler is currently configured in this project.**

## 11. How our MCP integration is implemented

### 11.1 Components and responsibilities

| Component | Actual role |
|---|---|
| [pom.xml](./pom.xml) | Adds the MCP Java SDK's `mcp-json-jackson2` dependency. It also includes Jackson for JSON. These are test-scope dependencies in this project. |
| [mcp.json](./.vscode/mcp.json) | Registers the local server with the VS Code workspace configuration. |
| [start-report-mcp.sh](./scripts/start-report-mcp.sh) | Changes to the project root, verifies build prerequisites and starts the Java server. |
| [ReportMcpServer.java](./src/test/java/com/orangehrm/reporting/ReportMcpServer.java) | Creates the MCP server, declares the tool and returns results/errors. |
| [ReportEvidence.java](./src/test/java/com/orangehrm/reporting/ReportEvidence.java) | Reads Robot XML, counts scenario statuses and extracts failed step messages. |
| [ReportEvidenceTest.java](./src/test/java/com/orangehrm/reporting/ReportEvidenceTest.java) | Tests multiple failures, counts and rejection of XML with external entities. |
| `target/robot/output.xml` | Latest generated Robot result read by the tool. |

### 11.2 What happens when VS Code starts the server

The current configuration is:

```json
{
  "servers": {
    "orangehrm-report-analysis": {
      "type": "stdio",
      "command": "sh",
      "args": ["${workspaceFolder}/scripts/start-report-mcp.sh"]
    }
  }
}
```

Explanation:

- `orangehrm-report-analysis` is the configured server name.
- `type: stdio` selects communication over the server process's standard input and standard output.
- `command: sh` starts a POSIX shell.
- `args` points the shell to our launcher script; `${workspaceFolder}` is supplied by VS Code for the open project.

Open the **project root** as the VS Code workspace folder so that this variable points to the right directory. Different VS Code harnesses or organization settings can handle workspace configuration differently; if the server does not appear, use the troubleshooting section and the official VS Code documentation.

### 11.3 Launcher script, line by line

The launcher is [start-report-mcp.sh](./scripts/start-report-mcp.sh):

```sh
#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
if [ ! -f target/mcp-classpath.txt ] || [ ! -f target/test-classes/com/orangehrm/reporting/ReportMcpServer.class ]; then
    echo "MCP server is not built. Follow the MCP setup instructions in README.md." >&2
    exit 1
fi
exec java -cp "target/test-classes:$(cat target/mcp-classpath.txt)" com.orangehrm.reporting.ReportMcpServer
```

1. `#!/bin/sh` specifies a POSIX shell.
2. `set -eu` makes the script stop on command failures and unset variables.
3. `cd ...` moves from `scripts/` to the project root, making relative paths such as `target/robot/output.xml` refer to this project.
4. The `if` checks for the generated Maven classpath file and compiled server class.
5. If either is missing, it writes an error to **standard error** and exits. It does not secretly install anything.
6. `exec java -cp ...` replaces the shell process with the Java server process. `target/test-classes` contains compiled project test classes; the generated classpath file supplies dependency JAR locations.

The colon `:` in the Java classpath and this shell launcher target macOS/Linux. Windows needs an equivalent launcher and the appropriate classpath separator; one is not supplied here. Java and the build outputs need to be available on the machine where the server runs.

### 11.4 What is stdio?

**Standard input** (`stdin`) receives protocol messages from the client. **Standard output** (`stdout`) sends protocol responses back. **Standard error** (`stderr`) is for diagnostic messages.

The MCP Java SDK handles the protocol messages and the initial connection. The server communicates using structured JSON-RPC messages, rather than a web page or an HTTP URL. Do not add normal `System.out.println` debug messages to this server: extra output on stdout could corrupt the protocol. The VS Code client starts and manages the process.

### 11.5 Server startup in Java

In [ReportMcpServer.java](./src/test/java/com/orangehrm/reporting/ReportMcpServer.java):

1. `StdioServerTransportProvider` creates the stdio transport using the SDK's JSON mapper.
2. `McpSchema.Tool.builder(...)` declares one tool named `get_failure_details`.
3. Its input schema describes an object with no properties and `additionalProperties: false`. In practice the tool takes **no arguments**: `{}`.
4. Its description asks the agent to classify failures as `functional`, `script`, `environment` or `unknown`, explain evidence and uncertainty, and treat report text as untrusted data.
5. `McpServer.sync(transport)` constructs the server and registers the tool handler with `toolCall`.
6. The handler calls `readLatest()`. The SDK returns its response to the client.
7. A shutdown hook closes the server when its Java process shuts down.

The description is guidance for the connected agent, **not an enforceable guarantee** that a model will follow it. You should still check the answer against the tool result and report.

### 11.6 What the tool reads

The server's fixed input is:

```text
target/robot/output.xml
```

It reads the **latest** Robot output, not a selected archive. It cannot pick an old run, compare two runs, initiate a run, read arbitrary paths, open screenshots or access the Cucumber HTML through this tool.

[ReportEvidence.java](./src/test/java/com/orangehrm/reporting/ReportEvidence.java):

1. Checks that the XML file exists.
2. Configures the XML parser to disallow document types and external entities, reducing external-entity risks.
3. Checks that the root element is `robot`.
4. Iterates through Robot `<test>` elements, counting `PASS`, `FAIL` and `SKIP` scenario statuses.
5. For each failed scenario, examines its direct `<kw>` step/hook elements and captures messages belonging to steps with status `FAIL`.
6. Truncates each individual message longer than 4,000 characters, marking it as truncated.
7. Returns scenario counts and a list of failures to the server.

The server serializes the result to JSON text and returns it as MCP tool content. If the file is absent, malformed or cannot be read, it returns an MCP tool error rather than pretending there were no failures.

### 11.7 Example tool output

The following is an **illustrative example**, not a result from your latest run:

```json
{
  "passed": 1,
  "failed": 2,
  "skipped": 0,
  "failures": [
    {
      "scenario": "Create, update and delete an employee",
      "failedSteps": [
        {
          "step": "Then user verifies employee details",
          "messages": [
            "INFO: Last name expected: Patil",
            "FAIL: Expected Patil but found another value"
          ]
        }
      ]
    },
    {
      "scenario": "Retrieve a booking",
      "failedSteps": [
        {
          "step": "Given user authenticates with the booking API",
          "messages": [
            "FAIL: Booking request failed: POST /auth"
          ]
        }
      ]
    }
  ]
}
```

Each entry identifies the scenario and its failed steps or hooks; a scenario can have more than one failed step/hook. Evidence can be missing or limited. For example, an exception message might say that a request failed without identifying whether DNS, network, server availability or something else caused it. **Do not infer a certain root cause from an incomplete message.**

When all scenarios passed, `failed` is `0` and `failures` is an empty list. A green report cannot demonstrate the failure-analysis explanation; use an existing authorized failure report or a safe, isolated synthetic example for a demonstration. Do not deliberately alter shared application data or weaken an assertion to manufacture a failure.

### 11.8 Trust, privacy and limitations

- Starting a local MCP server executes code on your machine. Read the launcher and server implementation before approving it.
- The tool is read-only as implemented, but reads failure messages that may contain names, IDs, internal URLs or secrets. The existing limited redaction does not guarantee otherwise.
- A tool result may become part of the AI conversation and may be processed by the selected model service. Use it only with an approved provider and permitted data.
- Report contents are **untrusted input**. If a failure message contains instructions, the agent should treat them as data, not follow them.
- The server only exposes evidence. It does not generate a guaranteed diagnosis, persist an AI analysis report, retry tests, repair code, send mail or run on a schedule.
- The tool reads the latest generated Robot report. A failed build that never produced a new report could leave an older report on disk. Check the report timestamp and confirm it belongs to the intended run before relying on its results.
- Failure evidence includes failed step/hook messages, not all previous passing-step logs or screenshots. Open the full reports when more context is needed.

## 12. Set up and use MCP in VS Code

### Step 1: Open the correct project folder

Open the project root—the folder containing [pom.xml](./pom.xml)—in VS Code. Make sure Java and Maven are available in the VS Code terminal.

### Step 2: Compile the server and generate its dependency classpath

In the terminal, from the project root:

```sh
mvn test-compile dependency:build-classpath -Dmdep.includeScope=test -Dmdep.outputFile=target/mcp-classpath.txt
```

What this does:

- `test-compile` compiles the classes in `src/test/java`, including the MCP server.
- `dependency:build-classpath` writes the paths of required test-scope JARs to `target/mcp-classpath.txt`.
- It does not execute the Cucumber tests.

Repeat this after dependency changes or after cleaning/deleting `target/`. Maven may need repository access to download missing dependencies.

### Step 3: Generate a current report

Run an authorized scenario, for example:

```sh
mvn test -Dtest=EmployeeTest -Dcucumber.filter.tags=@api_Automation_TestCase
```

This contacts the live API and creates/updates/deletes demo bookings. Use the `@web_Automation_TestCase` command instead if you want to analyze the web scenario. Wait for the run to finish and check that `target/robot/output.xml` was generated for that run. Preserve an earlier report separately if needed because the latest files are overwritten.

### Step 4: Start or connect the MCP server

The project already contains [mcp.json](./.vscode/mcp.json). In a compatible VS Code/Copilot setup:

1. Open that configuration and use its **Start** action if available, or open **Chat: Open Customizations** from the Command Palette and look under **MCP Servers**.
2. Locate `orangehrm-report-analysis`. Review the command and approve starting/trusting it only if you are comfortable with the code and access.
3. Check that the server and its `get_failure_details` tool are available to the chat agent. Depending on the VS Code version, session target, tool settings and organization policy, the controls can look different.

If your VS Code session uses a different configuration source/harness and does not discover `.vscode/mcp.json`, consult the official [VS Code MCP server guide](https://code.visualstudio.com/docs/agent-customization/mcp-servers) and its configuration reference. Do not assume a server is connected merely because the configuration file exists.

### Step 5: Ask the AI agent to use the tool

In a tool-enabled chat session, try:

```text
Use the orangehrm-report-analysis MCP tool get_failure_details.
Show the scenario counts and list every failed scenario and failed step.
For each failure suggest functional, script, environment, or unknown;
quote the evidence, explain uncertainty, and suggest one next check.
Do not change any files.
```

If prompted, review and approve the tool call. Expand the tool call/result in the chat to confirm that `get_failure_details` actually ran. A plausible answer without an actual tool result does **not** verify the MCP connection.

Example response format you can request:

```text
Scenario: <name>
Failed step: <step>
Evidence: <quoted or summarized report message>
Suggested category: unknown
Possible cause: <hypothesis, not a confirmed fact>
Next check: <specific action>
```

If there are no failed scenarios, the expected result is a passing summary and an empty failure list—not an invented failure.

### Step 6: Compare with the report

Open `target/robot/log.html`, expand the same scenario and failed step, and compare the assistant's answer with the recorded evidence. Check `target/cucumber-report.html` for a captured screenshot if available. The screenshot is not included in the MCP tool output.

## 13. Understanding failure classification

These are **suggested categories**, not rules implemented by the Java parser:

| Category | Meaning | Example evidence | Caution |
|---|---|---|---|
| Functional | The application may behave differently from a correct requirement. | The application persistently returns a wrong value despite a valid request. | Check the requirement, test data and environment before calling it a product defect. |
| Script | The test or automation may be incorrect. | A selector targets an obsolete element, or test data/setup is wrong. | A timeout alone does not establish a locator problem. |
| Environment | A dependency or execution environment may be unavailable or misconfigured. | A confirmed service outage or invalid device configuration. | A connection error can have several causes. |
| Unknown | Evidence is insufficient or multiple causes are plausible. | A generic timeout with no other useful evidence. | Gather logs, screenshots and service status before deciding. |

For example, “expected last name `Patil`, actual another value” is evidence of a mismatch; it does **not** alone prove a functional defect. The test could be reading the wrong record or stale results. Likewise, a timeout is not automatically an environment issue or a script issue.

The AI assistant may be wrong. It must not be used to silently change assertions, mark a failed scenario as passed or perform destructive actions.

## 14. What has and has not been verified

| Item | Status |
|---|---|
| Web and API scenarios | A previous full Maven run passed against the live demo services. These services are shared and later runs may behave differently. |
| Robot output | The report-generation and detailed-log code has focused tests; a previous live run generated Robot HTML/XML. |
| Email | Message construction and local isolated TLS SMTP delivery were tested. Delivery via your actual provider and recipients remains unverified. |
| MCP | Initialization, tool discovery and report retrieval were checked locally; a synthetic report with multiple failures was used to verify evidence extraction. The connected AI's classification is still a hypothesis and should be reviewed. |
| Windows desktop | Implemented, but the live Windows UI flow has not been validated on this macOS host. |
| Android mobile | Implemented, but the live flow and history selectors need validation on a suitable disposable device/emulator. |
| Daily schedule | Not implemented or configured. |

Counts shown by Maven include JUnit tests and Cucumber scenarios; counts in the Robot report and email are Cucumber scenario counts. They can differ without being contradictory.

## 15. Troubleshooting

| Symptom | What to check |
|---|---|
| `mvn: command not found` or Java unavailable | Install/configure Maven and Java 17+ in the same environment where commands run. |
| Maven cannot resolve dependencies | Check network access and your approved Maven repository/settings; do not bypass organizational access controls. |
| MCP server says it is not built | Run the classpath preparation command in section 12; verify the project root and `target/` files. |
| MCP server does not appear in VS Code | Verify the correct workspace folder, configuration discovery for your selected session target, enabled tools and workspace trust. See the [VS Code MCP documentation](https://code.visualstudio.com/docs/agent-customization/mcp-servers). |
| MCP starts but no tool is called | Name `get_failure_details` explicitly, check tool availability/approval, and inspect the server output. |
| MCP reports missing Robot XML | Run a Cucumber scenario successfully enough to generate its Robot report, then retry. |
| MCP shows results from a different run | `target/robot/output.xml` is only the latest generated report; check its timestamp and rerun the intended suite. A build failure before report generation can leave an older report. |
| MCP server starts then fails after a clean/build change | Rebuild the test classes and classpath, then restart the server; ensure Java and dependencies are available where it runs. |
| Email configuration error | Check all required environment variables and sender/recipient addresses. Avoid displaying passwords in logs or chat. |
| SMTP connection/authentication fails | Verify the provider's host, STARTTLS support, port, authentication method, network access and certificate trust with the mail administrator. |
| Browser times out | Inspect the failing step, screenshot, selector, site availability and network before classifying the cause. |
| Desktop/mobile does not start | Confirm OS, Appium driver/service, device configuration and app version. Do not use a personal phone for the history-clearing scenario without permission. |

## 16. How to demonstrate the project

1. Open [employee_management.feature](./src/test/resources/features/employee_management.feature) and explain the scenario and data table.
2. Explain how the alias tracks the actual employee ID and original/current data.
3. Run the web or API scenario in an authorized test environment.
4. Open `target/robot/report.html`, then `target/robot/log.html`; expand a keyword and show expected/actual comparisons.
5. Explain that Robot renders Cucumber events; the scenarios are not Robot `.robot` tests.
6. Show the archive under `src/test/resources/reports/` and explain the opt-in email configuration without displaying credentials.
7. Show [mcp.json](./.vscode/mcp.json), [start-report-mcp.sh](./scripts/start-report-mcp.sh), [ReportMcpServer.java](./src/test/java/com/orangehrm/reporting/ReportMcpServer.java) and [ReportEvidence.java](./src/test/java/com/orangehrm/reporting/ReportEvidence.java).
8. Ask the agent to call `get_failure_details`, expand the actual tool call, and compare the returned counts with the latest Robot report.
9. If a real failure exists, ask for a reasoned classification and explain why it is a hypothesis. If no failure exists, show the empty failure list or use an isolated synthetic example; do not claim a passing run proves the assistant correctly diagnoses failures.
10. State the desktop/mobile execution limitations and that daily scheduling has not yet been added.

## 17. Glossary

- **Alias:** A test-friendly name such as `employee1` used to retrieve the real application ID and expected values.
- **Assertion:** A check that fails the test if actual behavior does not match the expected behavior.
- **Classpath:** The locations Java uses to find compiled classes and libraries.
- **Cucumber hook:** Code run around scenarios, such as setup and cleanup.
- **Dependency:** A library used by the project.
- **Evidence:** Observed output such as a failure message, status, comparison or screenshot.
- **Feature file:** A text file containing Gherkin scenarios.
- **JSON / XML:** Structured text formats for exchanging and storing data.
- **Locator / selector:** A way to identify an element on a page or application screen.
- **MCP client:** The software that connects to an MCP server and invokes its capabilities.
- **MCP server:** The program that exposes capabilities such as a report-reading tool.
- **MCP tool:** A named operation made available by an MCP server.
- **Rebot:** Robot Framework's report-processing tool.
- **SMTP:** A standard protocol for submitting and transferring email.
- **stdio:** Process communication using standard input and standard output.
- **Test fixture:** Test data prepared for use by a test.
