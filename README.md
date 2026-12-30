# GeserTepi

GeserTepi is an Android app that lets you adjust media volume or screen
brightness by swiping vertically along the left or right edge of the screen.

## Build the APK

Push the repository to GitHub or run the **Build APK** workflow manually from
the **Actions** tab. When the workflow completes, download the `GeserTepi-apk`
artifact; it contains `app-debug.apk`.

To build locally, use JDK 17, Android SDK platform 35, and Gradle 8.9:

```sh
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Use the app

Install and open the APK, grant the overlay and change-system-settings
permissions, then tap **AKTIFKAN**. Swipe vertically on the left edge to adjust
brightness and on the right edge to adjust media volume. Use **MATIKAN** to
stop the service.
