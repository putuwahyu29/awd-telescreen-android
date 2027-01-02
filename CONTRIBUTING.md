# Contributing

Thanks for your interest in TeleScreen.

## Reporting bugs

Open an [issue](https://github.com/putuwahyu29/awd-telescreen-android/issues/new/choose) with the app version, your device (TV or phone model and
Android version), the steps to reproduce the problem, and a screenshot
if it helps. Never include your `api_hash`, verification codes, or
Telegram password in an issue.

## Pull requests

1. Fork the repository and create a branch from `main`.
2. Keep changes focused. Match the existing Kotlin and Compose style,
   and keep the TV (D-pad) and phone (touch) layouts both working.
3. Run the unit tests before opening the pull request:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
   ```

4. Describe what changed and why in the pull request.

Please keep secrets, keystores, and compiled APKs out of Git commits.
