#!/data/data/com.termux/files/usr/bin/sh
# Usage: sh push.sh https://github.com/YOUR-NAME/YOUR-REPO.git
# When git asks for a password, paste your GitHub Personal Access Token (not your account password).
set -e
[ -n "$1" ] || { echo "Usage: sh push.sh <repo-url>"; exit 1; }
git init -b main 2>/dev/null || true
git add -A
git commit -m "Indic keyboard" || true
git remote remove origin 2>/dev/null || true
git remote add origin "$1"
git push -u origin main
