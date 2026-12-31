#!/usr/bin/env python3
"""usage: run-stats.py LOG... > rows.csv   (LOG may be .log or .log.gz; handles the old raw-JSON and the new short log formats)

One CSV row per run: who, which model, how long, how many model steps and how long they took, token spending, tool calls
(total, failed, per tool), communication (chat sent/read/seen, teammates, goals) and the last thing the bot said."""
import csv, gzip, json, os, re, sys, collections

TOOL_CALL = re.compile(r'^AI (?:>>>|-> MCP) \[tool call (\S+)\] ')
TOOL_RES = re.compile(r'^AI (?:<<<|<- MCP) \[tool (result|error) (\S+)\]')
STEP_FIN = re.compile(r'^STEP finish \((\S*)\) tokens in=(\d+) out=(\d+) reasoning=(\d+)(?: cache_read=(\d+) cache_write=(\d+))?(?: t=(\d+)s)?')
STEP_START = re.compile(r'^STEP start(?: t=(\d+)s)?')
PLAN = re.compile(r'Run plan: player=(\S+), server=(\S+), model=(\S+), turns=(\d+), duration=(\S+)')
TOTAL = re.compile(r'Total time:\s+(?:(\d+):)?(\d+)(?:\.\d+)?\s*(min|s)')


def prefix(name):
    return re.sub(r'^luanti(?:bot|mcp)_', '', name)


def read(path):
    op = gzip.open if path.endswith('.gz') else open
    with op(path, 'rt', errors='replace') as f:
        return f.read().split('\n')


def stats(path):
    lines = read(path)
    r = collections.OrderedDict()
    name = os.path.basename(path)
    r['run'] = re.sub(r'\.log(\.gz)?$', '', name)
    r['player'] = r['model'] = r['duration_plan'] = ''
    calls, fails, reasons = collections.Counter(), collections.Counter(), collections.Counter()
    tok = collections.Counter()
    steps = fin = 0
    step_t = []
    last_start = None
    chat_sent = chat_read = seen = 0
    senders, goals_seen, goals_done, goal_acks = set(), 0, 0, 0
    deaths = respawns = 0
    last_say = ''
    cur = None
    wall = 0
    for i, l in enumerate(lines):
        m = PLAN.search(l)
        if m and not r['player']:
            r['player'], r['model'], r['duration_plan'] = m.group(1), m.group(3), m.group(5)
        m = TOTAL.search(l)
        if m:
            wall = (int(m.group(1) or 0) * 60 + int(m.group(2))) if m.group(3) == 'min' else int(m.group(2))
        m = STEP_START.match(l)
        if m:
            steps += 1
            last_start = int(m.group(1)) if m.group(1) else None
        elif l.startswith('{"type":"step_start"') or '"type":"step_start"' in l[:60]:
            steps += 1
        m = STEP_FIN.match(l)
        if m:
            fin += 1
            tok['in'] += int(m.group(2)); tok['out'] += int(m.group(3)); tok['reasoning'] += int(m.group(4))
            tok['cache_read'] += int(m.group(5) or 0); tok['cache_write'] += int(m.group(6) or 0)
            if m.group(7) and last_start is not None:
                step_t.append(int(m.group(7)) - last_start)
        elif '"type":"step_finish"' in l:
            fin += 1
            t = re.search(r'"tokens":\{"input":(\d+),"output":(\d+),"reasoning":(\d+),"cache":\{"read":(\d+),"write":(\d+)', l)
            if t:
                for k, v in zip(('in', 'out', 'reasoning', 'cache_read', 'cache_write'), t.groups()):
                    tok[k] += int(v)
            ts = re.search(r'"timestamp":(\d+)', l)
        m = TOOL_CALL.match(l)
        if m:
            t = prefix(m.group(1))
            calls[t] += 1
            if t == 'chat': chat_sent += 1
            if t == 'chat_read': chat_read += 1
            if t == 'respawn': respawns += 1
            if t == 'chat':
                msg = re.search(r'"message":"((?:[^"\\]|\\.)*)"', l)
                if msg and re.match(r'\[(goal )?done', msg.group(1), re.I): goals_done += 1
                if msg and re.match(r'\[goal\]', msg.group(1), re.I): goal_acks += 1
        m = TOOL_RES.match(l)
        if m:
            t = prefix(m.group(2))
            ok = None
            if m.group(1) == 'error':
                ok = False
            for nxt in lines[i + 1:i + 12]:
                if '"ok": false' in nxt: ok = False; break
                if '"ok": true' in nxt: ok = True; break
            if ok is False:
                fails[t] += 1
                for nxt in lines[i + 1:i + 6]:
                    mm = re.search(r'"reason": "(\w+)"', nxt)
                    if mm: reasons[mm.group(1)] += 1; break
        mm = re.match(r'\s*"sender": "([^"]*)"', l)
        if mm:
            seen_sender = mm.group(1)
            if seen_sender and seen_sender != r['player']: senders.add(seen_sender)
        mm = re.match(r'\s*"text": "((?:[^"\\]|\\.)*)"', l)
        if mm:
            seen += 1
            who = re.match(r'<([^>]+)> ', mm.group(1))
            if who and who.group(1) != r['player']: senders.add(who.group(1))
            if re.match(r'(?i)\s*goal:', mm.group(1)) or re.search(r'> *goal:', mm.group(1), re.I): goals_seen += 1
        if re.search(r'"dead": true', l): deaths += 0
        if l.startswith('AI >>> ') and not l.startswith('AI >>> ['): last_say = l[7:]
    r['wall_s'] = wall
    r['steps'] = steps
    r['tokens_in'] = tok['in']; r['tokens_out'] = tok['out']; r['tokens_reasoning'] = tok['reasoning']
    r['tokens_cache_read'] = tok['cache_read']; r['tokens_cache_write'] = tok['cache_write']
    r['tokens_total'] = sum(tok.values())
    r['model_time_s'] = sum(step_t) if step_t else ''
    r['avg_step_s'] = round(sum(step_t) / len(step_t), 1) if step_t else ''
    r['tool_calls'] = sum(calls.values())
    r['tool_failed'] = sum(fails.values())
    r['chat_sent'] = chat_sent; r['chat_read'] = chat_read
    r['chat_msgs_seen'] = seen; r['teammates_seen'] = len(senders)
    r['goals_from_ondra_seen'] = goals_seen; r['goal_acks'] = goal_acks; r['done_reports'] = goals_done
    r['respawns'] = respawns
    for k in ('fill_region', 'dig_region', 'dig_forward', 'scan_region', 'notes', 'wait', 'craft', 'place', 'dig', 'dig_batch', 'goto', 'interact', 'read_signs'):
        r['n_' + k] = calls[k]
    r['top_failures'] = ';'.join(f'{k}:{v}' for k, v in reasons.most_common(3))
    r['calls_json'] = json.dumps(dict(calls.most_common()), separators=(',', ':'))
    r['last_say'] = last_say[:200].replace('\n', ' ')
    return r


if __name__ == '__main__':
    rows = [stats(p) for p in sys.argv[1:]]
    if rows:
        w = csv.DictWriter(sys.stdout, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)
