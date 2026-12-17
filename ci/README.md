# CI

`github-actions/android.yml` is the Android CI workflow (assemble, unit + Roborazzi screenshot
tests, lint). It lives here until it is copied to `.github/workflows/android.yml`: the
automation that bootstrapped this repo could not write workflow files. Once it is in
`.github/workflows/`, delete this folder.
