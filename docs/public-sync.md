# Keeping the public copy in sync

Two folders hold the same app:

| Folder | Job |
| --- | --- |
| `D:\DesenePlay` | Private source. All work happens here. |
| `D:\DesenePlay-public` | Clean public copy. This gets pushed to GitHub. |

Work only in the private repo. Then sync the public files over.

## Run a sync

Commit your work in the private repo first. The sync reads committed files only.

```powershell
# 1. Preview. Nothing is written.
powershell -NoProfile -ExecutionPolicy Bypass -File tools\sync-public.ps1

# 2. Copy the files.
powershell -NoProfile -ExecutionPolicy Bypass -File tools\sync-public.ps1 -Apply
```

Then, in `D:\DesenePlay-public`:

```powershell
git status
git diff
./gradlew testDebugUnitTest lintDebug assembleDebug
git add -A
git commit -m "Sync app changes from the private repo"
```

The script never commits or pushes. It stops if either folder has uncommitted work.

## What syncs, and what does not

| Rule | Detail |
| --- | --- |
| Syncs | Tracked files under `android/`, moved to the public root. Deletions sync too. |
| Never syncs | `ui-audit/`, `deseneplay_design_system/`, `.scratch/`, agent tool folders. They are outside `android/` or blocked in the script. |
| Public only | `LICENSE`, `.github/workflows/ci.yml`, `.gitattributes`, `.gitignore`, and `README.md` live only in the public copy. The script never overwrites them. |
| Blocked in the script | `android/.gitignore`, `android/run_gradle_tests.ps1`, `android/AGENTS.md`, `android/app/AGENTS.md`, `android/docs/ui-map/ui-map.html`, `android/docs/agents/*.md`. |

If you add a new private-only file under `android/`, add its path to `$blocked`
at the top of `tools/sync-public.ps1` before you sync.

## Screenshots

The public copy shows small JPG files in `docs/screenshots/`. Full-size PNG
captures stay private in `android/docs/live-qa/`. The script warns if a new
capture would enter the public copy. Shrink it by hand and put the JPG in
`docs/screenshots/` instead.

## Stay in sync

- Sync after each finished change, not before. A small, tested step is easy to review.
- If `git status` in the public copy shows a file you did not expect, stop. Read the diff before you commit.
- The public copy keeps its own small history. Do not merge the private history into it. Ever.
