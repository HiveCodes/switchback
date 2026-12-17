## What and why

<!-- What does this change do, and why? Link any related issue. -->

## How verified

<!-- The commands you ran, from android/, and anything you checked on a device or emulator. -->

```sh
./gradlew assembleDebug testDebugUnitTest verifyRoborazziDebug lintDebug
```

## Screenshots

<!-- For UI changes, include light and dark mode. Delete this section if nothing visible changed. -->

| Light | Dark |
| --- | --- |
|  |  |

## Checklist

- [ ] Tests added or updated for the behaviour I changed
- [ ] Screenshot baselines re-recorded with `./gradlew recordRoborazziDebug` and checked by eye (or not needed)
- [ ] No secrets or API keys committed
- [ ] Attribution intact (OpenStreetMap, OpenFreeMap and map tiles are still shown in the app)
