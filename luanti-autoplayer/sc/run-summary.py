#!/usr/bin/env python3
"""usage: run-summary.py stats.csv > summary.md   Averages per model over the runs that lasted a full session."""
import csv, sys, collections

rows = [r for r in csv.DictReader(open(sys.argv[1])) if int(r['steps'] or 0) >= 3 and int(r['wall_s'] or 0) >= 200]
by = collections.defaultdict(list)
for r in rows:
    by[r['model']].append(r)


def avg(rs, k):
    v = [float(r[k]) for r in rs if r[k] != '']
    return f'{sum(v) / len(v):.1f}' if v else '-'


print('# Run statistics\n')
print(f'{len(rows)} valid runs (at least 3 model steps and 200 s). Source: `stats.csv`, one row per run, built by `sc/run-stats.py` from the gzipped logs in this folder.\n')
print('| model | runs | wall s | steps | s/step | tokens (total) | tool calls | failed | chat sent | teammates seen | waits | fill_region | done reports |')
print('|---|---|---|---|---|---|---|---|---|---|---|---|---|')
for m, rs in sorted(by.items(), key=lambda kv: -len(kv[1])):
    print(f"| {m} | {len(rs)} | {avg(rs,'wall_s')} | {avg(rs,'steps')} | {avg(rs,'avg_step_s')} | {avg(rs,'tokens_total')} | {avg(rs,'tool_calls')} | {avg(rs,'tool_failed')} | {avg(rs,'chat_sent')} | {avg(rs,'teammates_seen')} | {avg(rs,'n_wait')} | {avg(rs,'n_fill_region')} | {avg(rs,'done_reports')} |")
print('\nColumns in `stats.csv`: run, player, model, planned duration, wall seconds, model steps, token counts (in, out, reasoning, cache read/write, total), model time and seconds per step (only in logs from run 175 on), tool calls and failures with the top failure reasons, per-tool counts, chat sent/read/seen, teammates seen, goals seen from Ondra, goal acknowledgements, done reports, respawns, the last thing the bot said. Token counts are only in runs from about 142 on; `-` means not recorded.')
