#!/usr/bin/env python3
"""Checks usage_test_vectors.json: recomputes every case's `expected` block
with a Python mirror of the Kotlin implementation (ProviderUsage.kt,
StoredUsage.kt, ModelKey.kt, UsageReport.kt) and compares. Exit 1 on any
mismatch. ModelKey.kt's regular expressions are the ones below.
"""
import json, re
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo

MAX_COUNT = 2**53 - 1

# ---- UsageNumbers -------------------------------------------------------
def count(v):
    if isinstance(v, bool):
        return None
    if isinstance(v, int):
        return 0 if (v < 0 or v > MAX_COUNT) else v
    if isinstance(v, float):
        if v != v or v < 0 or v > float(MAX_COUNT):
            return 0
        return int(v)  # truncate toward zero
    return None

def provider(o, key):
    return count(o[key]) if key in o else None

def stored(o, *keys):
    for k in keys:
        if k in o:
            return count(o[k]) if count(o[k]) is not None else 0
    return 0

# ---- UsageChunk + parsers ------------------------------------------------
class Chunk:
    def __init__(self, input=None, cacheRead=None, cacheWrite=None, output=None,
                 reasoning=None, cacheKeyPresent=False, contextTokens=None):
        self.input = input; self.cacheRead = cacheRead; self.cacheWrite = cacheWrite
        self.output = output; self.reasoning = reasoning
        self.cacheKeyPresent = cacheKeyPresent; self.contextTokens = contextTokens

def sat(x):
    return max(0, min(x, 2**31 - 1))

def to_llm(c):
    return {
        'inputTokens': sat(c.input or 0),
        'outputTokens': sat(c.output or 0),
        'cacheCreationInputTokens': sat(c.cacheWrite) if (c.cacheWrite or 0) > 0 else None,
        'cacheReadInputTokens': sat(c.cacheRead) if (c.cacheRead or 0) > 0 else None,
        'latestContextTokens': sat(c.contextTokens or 0),
        'reasoningTokens': c.reasoning,
        'cacheReported': c.cacheKeyPresent,
    }

def p_anthropic(u):
    cw = provider(u, 'cache_creation_input_tokens')
    cr = provider(u, 'cache_read_input_tokens')
    i = provider(u, 'input_tokens')
    return Chunk(input=i, cacheRead=cr, cacheWrite=cw,
                 output=provider(u, 'output_tokens'), reasoning=None,
                 cacheKeyPresent=(cr is not None or cw is not None), contextTokens=i)

def max_present(*vals):
    vals = [v for v in vals if v is not None]
    return max(vals) if vals else None

def p_openai_chat(u):
    det = u.get('prompt_tokens_details')
    cr = max_present(provider(det, 'cached_tokens') if det else None,
                     provider(u, 'prompt_cache_hit_tokens'),
                     provider(u, 'cached_tokens'))
    cw = max_present(provider(det, 'cache_write_tokens') if det else None,
                     provider(det, 'cache_creation_input_tokens') if det else None)
    prompt = provider(u, 'prompt_tokens')
    crv = cr or 0; cwv = cw or 0
    if prompt is None:
        inp = None
    elif prompt - crv - cwv >= 0:
        inp = prompt - crv - cwv
    elif prompt - crv >= 0:
        inp = prompt - crv
    else:
        inp = prompt
    ctd = u.get('completion_tokens_details')
    return Chunk(input=inp, cacheRead=cr, cacheWrite=cw,
                 output=provider(u, 'completion_tokens'),
                 reasoning=(provider(ctd, 'reasoning_tokens') if ctd else None),
                 cacheKeyPresent=(cr is not None or cw is not None), contextTokens=prompt)

def p_openai_responses(u):
    total = provider(u, 'input_tokens')
    det = u.get('input_tokens_details')
    cr = provider(det, 'cached_tokens') if det else None
    if total is None:
        inp = None
    elif cr is not None:
        d = total - cr
        inp = d if d >= 0 else total
    else:
        inp = total
    otd = u.get('output_tokens_details')
    return Chunk(input=inp, cacheRead=cr, cacheWrite=None,
                 output=provider(u, 'output_tokens'),
                 reasoning=(provider(otd, 'reasoning_tokens') if otd else None),
                 cacheKeyPresent=(cr is not None), contextTokens=total)

def p_gemini(u):
    prompt = provider(u, 'promptTokenCount')
    cached = provider(u, 'cachedContentTokenCount')
    cand = provider(u, 'candidatesTokenCount')
    thoughts = provider(u, 'thoughtsTokenCount')
    return Chunk(input=(max(prompt - (cached or 0), 0) if prompt is not None else None),
                 cacheRead=cached, cacheWrite=None,
                 output=(None if (cand is None and thoughts is None) else (cand or 0) + (thoughts or 0)),
                 reasoning=thoughts, cacheKeyPresent=(cached is not None), contextTokens=prompt)

PARSERS = {'anthropic': p_anthropic, 'openai_chat': p_openai_chat,
           'openai_responses': p_openai_responses, 'gemini': p_gemini}

def merge_chunk(state, c):
    if state is None:
        return c
    newly = c.cacheRead is not None and c.cacheRead > (state.cacheRead or 0)
    def maxf(a, b):
        return a if b is None else max(a or 0, b)
    if c.input is None:
        inp = state.input
    elif newly:
        inp = c.input
    else:
        inp = max(state.input or 0, c.input)
    return Chunk(input=inp, cacheRead=maxf(state.cacheRead, c.cacheRead),
                 cacheWrite=maxf(state.cacheWrite, c.cacheWrite),
                 output=maxf(state.output, c.output), reasoning=maxf(state.reasoning, c.reasoning),
                 cacheKeyPresent=(state.cacheKeyPresent or c.cacheKeyPresent),
                 contextTokens=c.contextTokens)

def merge_llm(state, nxt):
    # every LLMUsage here carries a chunk, so both folds are identical
    if state is None:
        return nxt
    merged = merge_chunk(state['_chunk'], nxt['_chunk'])
    out = to_llm(merged); out['_chunk'] = merged
    return out

# ---- StoredUsageJson ------------------------------------------------------
def parse_stored(text):
    if text is None or (isinstance(text, str) and not text.strip()):
        return ('NoUsage', None)
    try:
        o = json.loads(text)
        if not isinstance(o, dict):
            return ('Invalid', None)
    except Exception:
        return ('Invalid', None)
    out = stored(o, 'outputTokens')
    u = {
        'input': stored(o, 'inputTokens'),
        'cacheRead': stored(o, 'cacheReadTokens', 'cacheReadInputTokens'),
        'cacheWrite': stored(o, 'cacheCreationTokens', 'cacheCreationInputTokens'),
        'output': out,
        'reasoning': (min(count(o['reasoningTokens']) if count(o['reasoningTokens']) is not None else 0, out)
                      if 'reasoningTokens' in o else None),
        'cacheReported': o.get('cacheReported') if isinstance(o.get('cacheReported'), bool) else None,
        'copied': o.get('copied') is True,
    }
    return ('Valid', u)

def usage_text(v):
    if v is None:
        return None
    if isinstance(v, dict):
        return json.dumps(v, separators=(',', ':'))
    return str(v)

# ---- ModelKey ---------------------------------------------------------------
CHANNEL_PREFIX = re.compile(r'^[a-z]{2,3}:(?=[a-z][a-z0-9.]*-)')
DATE_SUFFIX = re.compile(r'(-20\d{6}|-20\d\d-\d\d-\d\d|@20\d{6}|-(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01]))$')
LATEST_SUFFIX = re.compile(r'-latest$')
DOT_BETWEEN_DIGITS = re.compile(r'(?<=\d)\.(?=\d)')

def merged_key(mid):
    s = mid.strip().lower()
    s = s.rsplit('/', 1)[-1]
    s = CHANNEL_PREFIX.sub('', s, count=1)
    s = DATE_SUFFIX.sub('', s, count=1)
    s = LATEST_SUFFIX.sub('', s, count=1)
    return DOT_BETWEEN_DIGITS.sub('-', s)

def exact_key(mid):
    return mid.strip()

# ---- UsageReport ------------------------------------------------------------
def ms_to_iso(msv, zone):
    z = ZoneInfo(zone)
    dt = datetime.fromtimestamp(msv / 1000, tz=timezone.utc).astimezone(z)
    off = dt.strftime('%z')
    off = off[:3] + ':' + off[3:]
    return dt.strftime('%Y-%m-%dT%H:%M:%S') + off

def iso_ms(iso, zone):
    # ISO with explicit offset (OffsetDateTime.parse equivalent)
    dt = datetime.fromisoformat(iso)
    return int(dt.timestamp() * 1000)

class Day:
    pass

def build_report(rows_in, q):
    zone = q['timezone']
    z = ZoneInfo(zone)
    copied = invalid = noUsage = 0
    counted = []
    live_by_id = {li['id']: li for li in q.get('liveInstances', [])}
    live_models = q.get('liveModels', [])
    for i, row in enumerate(rows_in):
        kind, u = parse_stored(usage_text(row.get('usage')))
        if kind == 'NoUsage':
            noUsage += 1
        elif kind == 'Invalid':
            invalid += 1
        elif u['copied']:
            copied += 1
        else:
            model = row.get('modelId') if row.get('modelId') is not None else row.get('sessionModelId')
            prov = None
            pt = row.get('providerType')
            if pt is not None and pt.strip():
                prov = pt
            if prov is None:
                pi = row.get('providerInstanceId')
                if pi is not None and pi.strip() and pi in live_by_id:
                    prov = live_by_id[pi]['providerType']
            if prov is None and model is not None:
                m = next((lm for lm in live_models if lm['id'] == model), None)
                if m:
                    prov = m['providerType']
            if prov is None:
                prov = 'unknown'
            counted.append({'i': i, 'row': row, 'u': u, 'model': model, 'provider': prov,
                            'cohort': (prov, merged_key(model or ''))})
    now = datetime.fromtimestamp(q['nowMs'] / 1000, tz=timezone.utc).astimezone(z)
    today = now.date()
    def start_of(d):
        return int(datetime(d.year, d.month, d.day, tzinfo=z).timestamp() * 1000)
    endMs = start_of(today + timedelta(days=1))
    rng = q['range']
    if rng == 'TODAY':
        start_date = today
    elif rng == 'LAST_7_DAYS':
        start_date = today - timedelta(days=6)
    elif rng == 'LAST_30_DAYS':
        start_date = today - timedelta(days=29)
    else:
        earlier = [c for c in counted if c['row']['atMs'] < endMs]
        if earlier:
            m = min(c['row']['atMs'] for c in earlier)
            start_date = datetime.fromtimestamp(m / 1000, tz=timezone.utc).astimezone(z).date()
        else:
            start_date = None
    startMs = start_of(start_date) if start_date else None
    included = [] if startMs is None else [c for c in counted if startMs <= c['row']['atMs'] < endMs]
    calendarDays = ((today - start_date).days + 1) if start_date else 0

    first = q.get('firstWeekday', 'monday')
    fwd = {'monday': 0, 'tuesday': 1, 'wednesday': 2, 'thursday': 3, 'friday': 4, 'saturday': 5, 'sunday': 6}[first]
    def week_start(d):
        return d - timedelta(days=(d.weekday() - fwd) % 7)
    gran = None
    if start_date:
        if rng == 'TODAY':
            gran = 'hour'
        elif rng in ('LAST_7_DAYS', 'LAST_30_DAYS'):
            gran = 'day'
        else:
            if (today - start_date).days + 1 <= 60:
                gran = 'day'
            else:
                weeks = (week_start(today) - week_start(start_date)).days // 7 + 1
                gran = 'week' if weeks <= 26 else 'month'
    bounds = []
    if start_date and gran:
        if gran == 'hour':
            t = datetime(start_date.year, start_date.month, start_date.day, tzinfo=z)
            end = start_of(today + timedelta(days=1))
            while int(t.timestamp() * 1000) < end:
                bounds.append(int(t.timestamp() * 1000)); t += timedelta(hours=1)
            bounds.append(end)
        elif gran == 'day':
            d = start_date
            while d <= today + timedelta(days=1):
                bounds.append(start_of(d)); d += timedelta(days=1)
        elif gran == 'week':
            d = week_start(start_date)
            last = week_start(today) + timedelta(weeks=1)
            while d <= last:
                bounds.append(start_of(d)); d += timedelta(weeks=1)
        else:
            d = start_date.replace(day=1)
            last = today.replace(day=1)
            last = (last.replace(day=28) + timedelta(days=7)).replace(day=1)
            while d <= last:
                bounds.append(start_of(d))
                d = (d.replace(day=28) + timedelta(days=7)).replace(day=1)

    class T:
        def __init__(s, input=0, cacheRead=0, cacheWrite=0, output=0):
            s.input = input; s.cacheRead = cacheRead; s.cacheWrite = cacheWrite; s.output = output
        @property
        def total(s): return s.input + s.cacheRead + s.cacheWrite + s.output
        @property
        def nonCached(s): return s.input + s.cacheWrite + s.output
        @property
        def inputInclCache(s): return s.input + s.cacheRead + s.cacheWrite
        def add(s, u):
            s.input += u['input']; s.cacheRead += u['cacheRead']
            s.cacheWrite += u['cacheWrite']; s.output += u['output']

    import bisect
    series = []
    if bounds:
        sums = [T() for _ in range(len(bounds) - 1)]
        for c in included:
            idx = bisect.bisect_right(bounds, c['row']['atMs']) - 1
            if 0 <= idx < len(sums):
                sums[idx].add(c['u'])
        series = [{'startMs': bounds[i], 'endMs': bounds[i + 1], 't': sums[i]} for i in range(len(sums))]

    cohorts_with_cache = {c['cohort'] for c in included if c['u']['cacheRead'] + c['u']['cacheWrite'] > 0}
    def capable(c):
        return (c['u']['cacheReported'] is True or c['u']['cacheRead'] + c['u']['cacheWrite'] > 0 or
                (c['u']['cacheReported'] is None and c['cohort'] in cohorts_with_cache))

    def totals_of(rows):
        t = T(); hitNum = 0; hitDen = 0; reasoning = None; anyOut = False; allRep = True
        for c in rows:
            u = c['u']
            t.add(u)
            if capable(c):
                hitNum += u['cacheRead']; hitDen += u['input'] + u['cacheRead'] + u['cacheWrite']
            if u['reasoning'] is not None:
                reasoning = (reasoning or 0) + u['reasoning']
            if u['output'] > 0:
                anyOut = True
                if u['reasoning'] is None:
                    allRep = False
        return {'t': t, 'reasoning': reasoning, 'reasoningComplete': anyOut and allRep,
                'hitNum': hitNum, 'hitDen': hitDen,
                'hitRate': (hitNum / hitDen if hitDen > 0 else None)}

    totals = totals_of(included)
    nonZero = [c for c in included if c['u']['input'] + c['u']['cacheRead'] + c['u']['cacheWrite'] + c['u']['output'] > 0]
    activeDays = len({datetime.fromtimestamp(c['row']['atMs'] / 1000, tz=timezone.utc).astimezone(z).date() for c in nonZero})
    sessions = len({c['row']['session'] for c in nonZero})
    dailyAvg = (totals['t'].total / calendarDays) if calendarDays > 0 else None

    def group_of(key, label, rows, rawIds=None, children=None):
        tt = totals_of(rows)
        return {'key': key, 'label': label, 't': tt['t'], 'hitNum': tt['hitNum'], 'hitDen': tt['hitDen'],
                'hitRate': tt['hitRate'], 'rawIds': rawIds or [],
                'children': (children if children and len(children) >= 2 else [])}

    def sorted_g(groups, pinned):
        rest = sorted([g for g in groups if g['key'] not in pinned], key=lambda g: (-g['t'].total, g['key']))
        for k in pinned:
            rest += [g for g in groups if g['key'] == k]
        return rest

    groups = []
    if q.get('groupBy', 'PROVIDER') == 'PROVIDER':
        byprov = {}
        for c in included:
            byprov.setdefault(c['provider'], []).append(c)
        for prov, rows in byprov.items():
            bychild = {}
            for c in rows:
                pi = c['row'].get('providerInstanceId')
                pi = pi.strip() if pi and pi.strip() else None
                k = 'unrecorded' if pi is None else (pi if pi in live_by_id else 'removed')
                bychild.setdefault(k, []).append(c)
            children = [group_of(k, (live_by_id[k]['name'] if k in live_by_id else None), r)
                        for k, r in bychild.items()]
            children = sorted_g(children, ['removed', 'unrecorded'])
            groups.append(group_of(prov, (prov if prov != 'unknown' else None), rows, children=children))
        groups = sorted_g(groups, ['unknown'])
    else:
        exact = q.get('exactModelId', False)
        bymodel = {}
        for c in included:
            k = (exact_key(c['model']) if exact else merged_key(c['model'])) if c['model'] is not None else ''
            bymodel.setdefault(k, []).append(c)
        for key, rows in bymodel.items():
            latest = max(rows, key=lambda c: (c['row']['atMs'], c['i']))
            label = None
            dn = latest['row'].get('modelDisplayName')
            if dn is not None and dn.strip():
                label = dn
            elif latest['model'] is not None and latest['model'].strip():
                label = latest['model']
            rawIds = sorted({c['model'] for c in rows if c['model'] is not None and c['model'].strip()})
            byprov = {}
            for c in rows:
                byprov.setdefault(c['provider'], []).append(c)
            children = [group_of(p, (p if p != 'unknown' else None), r) for p, r in byprov.items()]
            children = sorted_g(children, ['unknown'])
            groups.append(group_of(key, (None if key == '' else label), rows, rawIds=rawIds, children=children))
        groups = sorted_g(groups, [''])

    return {'startMs': startMs, 'endMs': (endMs if startMs is not None else None),
            'granularity': gran, 'copied': copied, 'invalid': invalid, 'noUsage': noUsage,
            'totals': totals, 'activeDays': activeDays, 'sessions': sessions,
            'calendarDays': calendarDays, 'dailyAvg': dailyAvg, 'series': series, 'groups': groups,
            'zone': zone, 't': None}

# ---- expected emitters ------------------------------------------------------
def r6(x):
    return round(x + 0.0, 6) if x is not None else None

def provider_expected(case):
    parse = PARSERS[case['options']['protocol']]
    chunk = None; llm = None
    for rec in case['records']:
        nxt = parse(rec)
        chunk = merge_chunk(chunk, nxt)
        nxt_llm = to_llm(nxt); nxt_llm['_chunk'] = nxt
        llm = merge_llm(llm, nxt_llm)
    return {
        'input': chunk.input or 0, 'cacheRead': chunk.cacheRead or 0,
        'cacheWrite': chunk.cacheWrite or 0, 'output': chunk.output or 0,
        **({'reasoning': chunk.reasoning} if chunk.reasoning is not None else {}),
        'cacheReported': chunk.cacheKeyPresent,
    }

def stored_expected(case):
    res = []
    for rec in case['records']:
        kind, u = parse_stored(usage_text(rec))
        if kind != 'Valid':
            res.append({'valid': False})
            continue
        x = {'valid': True, 'input': u['input'], 'cacheRead': u['cacheRead'],
             'cacheWrite': u['cacheWrite'], 'output': u['output'], 'copied': u['copied']}
        if u['reasoning'] is not None:
            x['reasoning'] = u['reasoning']
        if u['cacheReported'] is not None:
            x['cacheReported'] = u['cacheReported']
        res.append(x)
    return {'results': res}

def modelkey_expected(case):
    keys = []
    for kid in case['ids']:
        keys.append({'id': kid, 'key': merged_key(kid), 'exactKey': exact_key(kid)})
    return {'keys': keys}

def report_expected(case):
    q = dict(case['options'])
    q['nowMs'] = iso_ms(q['now'], q['timezone'])
    rows = []
    for r in case['records']:
        rows.append({'atMs': iso_ms(r['at'], q['timezone']), 'session': r['session'],
                     'modelId': r.get('modelId'), 'sessionModelId': r.get('sessionModelId'),
                     'modelDisplayName': r.get('modelDisplayName'),
                     'providerType': r.get('providerType'), 'providerInstanceId': r.get('providerInstanceId'),
                     'usage': r.get('usage')})
    rep = build_report(rows, q)
    zone = q['timezone']
    t = rep['totals']
    exp = {
        'range': (None if rep['startMs'] is None else
                  {'start': ms_to_iso(rep['startMs'], zone), 'end': ms_to_iso(rep['endMs'], zone)}),
        'granularity': rep['granularity'],
        'skipped': {'copied': rep['copied'], 'invalid': rep['invalid'], 'noUsage': rep['noUsage']},
        'totals': {'input': t['t'].input, 'cacheRead': t['t'].cacheRead, 'cacheWrite': t['t'].cacheWrite,
                   'output': t['t'].output, 'total': t['t'].total, 'nonCached': t['t'].nonCached,
                   'reasoningComplete': t['reasoningComplete'],
                   'hitNum': t['hitNum'], 'hitDen': t['hitDen'],
                   **({'reasoning': t['reasoning']} if t['reasoning'] is not None else {}),
                   **({'hitRate': r6(t['hitRate'])} if t['hitRate'] is not None else {}),
                   **({'cacheBasis': r6(t['hitDen'] / t['t'].inputInclCache)}
                      if t['t'].inputInclCache > 0 else {})},
        'activeDays': rep['activeDays'], 'sessions': rep['sessions'],
        'calendarDays': rep['calendarDays'],
        **({'dailyAvg': r6(rep['dailyAvg'])} if rep['dailyAvg'] is not None else {}),
        'series': [{'start': ms_to_iso(b['startMs'], zone), 'total': b['t'].total} for b in rep['series']],
        'seriesEnd': (ms_to_iso(rep['series'][-1]['endMs'], zone) if rep['series'] else None),
        'groups': [emit_group(g) for g in rep['groups']],
    }
    return exp

def emit_group(g):
    x = {'key': g['key'], 'total': g['t'].total}
    if g['label'] is not None:
        x['label'] = g['label']
    x['hitNum'] = g['hitNum']; x['hitDen'] = g['hitDen']
    if g['hitRate'] is not None:
        x['hitRate'] = r6(g['hitRate'])
    if g['rawIds']:
        x['rawIds'] = g['rawIds']
    if g['children']:
        x['children'] = [emit_group(c) for c in g['children']]
    return x

# ---- verifier --------------------------------------------------------------
KINDS = {'parse_provider': provider_expected, 'parse_stored': stored_expected,
         'model_key': modelkey_expected, 'report': report_expected}

def main():
    import sys
    path = sys.argv[1] if len(sys.argv) > 1 else 'usage_test_vectors.json'
    cases = json.load(open(path))['cases']
    bad = 0
    for c in cases:
        want = KINDS[c['kind']](c)
        got = c.get('expected')
        if got != want:
            bad += 1
            print('MISMATCH', c['name'])
    print('%d of %d cases match' % (len(cases) - bad, len(cases)))
    sys.exit(1 if bad else 0)

if __name__ == '__main__':
    main()
