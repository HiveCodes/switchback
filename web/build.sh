#!/bin/sh
# Assembles the static site in web/dist: the app files plus the bundled dataset (no second copy in git).
set -eu
cd "$(dirname "$0")"
rm -rf dist && mkdir -p dist
cp -R index.html app.js style.css logo-mark.svg logo-mark-dark.svg fonts vendor dist/
cp ../data/bundle/trails.json dist/
echo "Built web/dist"
