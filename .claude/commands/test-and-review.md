---
description: Write tests with the test-writer agent, then review them with the test-reviewer agent
argument-hint: "[class, feature or phase to test; default: current changes]"
---

Run the test pipeline for this target: $ARGUMENTS

If the target above is empty, use the code shown as changed or untracked by `git status`.

Run the steps one after another, never in parallel:

1. Start the `test-writer` subagent. Give it the target and wait for its report.
2. Start the `test-reviewer` subagent. Give it the target and the list of test files the writer changed.
3. If the verdict is `CHANGES NEEDED`, start `test-writer` again with the high and medium findings, then `test-reviewer` again. Do this at most once; report anything still open.

Finally, summarise for me: tests added, final run / failed counts, the reviewer's verdict, open findings, the endpoint table, and any production bugs found. Do not fix production code or commit unless I ask.
