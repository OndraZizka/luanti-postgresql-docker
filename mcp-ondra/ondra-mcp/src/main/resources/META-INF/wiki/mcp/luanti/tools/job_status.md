# job_status

Called as `luantibot_job_status`.

Poll one long-running job or list recent jobs; optionally wait for completion.

## Arguments

- `id` (string): Optional job id; omit to list recent jobs.
- `wait` (number; default 0.0): Maximum seconds to wait for a selected job.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
