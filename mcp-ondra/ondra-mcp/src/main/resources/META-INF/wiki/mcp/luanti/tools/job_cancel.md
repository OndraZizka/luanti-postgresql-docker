# job_cancel

Called as `luantibot_job_cancel`.

Cancel a long-running job and release any controls it holds.

## Arguments

- `id` (string): Job id; omit to cancel the current running job.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
