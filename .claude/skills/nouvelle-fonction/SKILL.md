---
name: nouvelle-fonction
description: Checklist for implementing a step of PLAN.md or any new feature or fix in Territoire Libre, from reading the plan to the commit. Use at the start of any development work in this repository.
---

# Implement a feature

1. Read the step in `PLAN.md` and the related architecture section. If the request contradicts the plan, tell the user before coding.
2. Look for existing code to reuse. Add no dependency outside the allowed list without the user's agreement.
3. Implement the smallest version that fully meets the step. Handle these cases when they apply: no region installed, permission refused, GPS off, no network, storage full, app killed midway, screen rotation.
4. Write text with the `textes-quebecois` skill.
5. Add unit tests for pure logic, then run `./gradlew testDebugUnitTest lintDebug`.
6. Check the feature in the running app with the `tester-app` skill: light and dark themes, airplane mode, font size at 200%.
7. Review the diff: no debug code, no unused resources, no personal data or absolute paths.
8. If the app changed, raise its version as described in `AGENTS.md`, "Versions and changelog". Tick the step in `PLAN.md` and record lasting decisions in `AGENTS.md`.
9. Make one commit in French without AI attribution. If the work is complete, run the "Automatic push" checks in `AGENTS.md`, then push the version branch. Once 0.1.11 is published, never work on `main` directly: see "Branches" in `AGENTS.md`.
10. Tell the user, in plain words, what changed, how to try it, and anything not tested.
