# HYDRO VISION Feed Calculator

Offline Android app for basic VMC milling and CNC turning calculations.

## Build
A push to main starts the GitHub Actions Android APK workflow. After a successful run, download the `HYDRO-VISION-Feed-Calculator-APK` artifact from the run summary.

## Safety
Automatic cutting values are starting estimates only. Verify tool-maker data, workholding, rigidity, coolant and machine limits before machining. This app is a basic calculator and not a validated manufacturer cutting database.

## Clean build
This commit triggers one fresh build after previous queued runs were cancelled.
