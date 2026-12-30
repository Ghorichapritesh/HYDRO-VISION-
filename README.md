# HYDRO VISION Feed Calculator

Offline Android app starter for VMC milling and CNC turning calculations.

## Build
GitHub Actions runs the Android Gradle build on every push to main and on manual workflow dispatch. Open the Actions tab and download the `HYDRO-VISION-Feed-Calculator-APK` artifact after a successful run.

## Safety
Automatic cutting values are starting estimates only. Verify the insert/tool manufacturer's data and machine/workholding limits before machining. This first build is a basic calculator, not a validated manufacturer cutting database.

## Build trigger
A fresh push to the main branch triggers a new Android APK build.
