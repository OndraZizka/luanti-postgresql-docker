# Session and finish

- Read `connected_for_seconds` in every `luantibot_status`. When it reaches the session length, stop, call `luantibot_disconnect` and summarize. Do not start a multi-step task with under 40 seconds left. An early disconnect may be refused.
- The decision-round limit does not shorten the stay: after the rounds are used keep doing status, chat and `luantibot_wait` checks until the timer is done.
- A wait is an observation break, not a task. If something safe is left to do, do it instead of chaining waits.
- Every model turn costs real time: prefer one wide observation over many probes, and use batch tools (`luantibot_place_batch`, `luantibot_dig_batch`) for short planned sequences.
- If the connection drops, reconnect and resume.
- Before a long route or batch, give one concise decision summary: observation, planned action, what makes you reassess.
- Final summary: where you went, shelter and stair coordinates, what you gathered or crafted, how day/night affected the plan, and any limitation or failure. Do not claim anything the tool results did not confirm.
