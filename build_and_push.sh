#!/bin/bash
set -e
git init
git add .
git commit -m "NowBar Root v2.0: One UI pill, blur, colors, lock-screen bar, live lyrics, Magisk"
gh repo create nvadarsh/NowBar-Root --public --source=. --remote=origin --push
echo "Pushed! GitHub Actions is building your APK."
