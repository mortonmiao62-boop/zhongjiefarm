"""Validate cases by default. --live uses a dedicated test account and creates analysis records only.
Never confirms plans/orders. Output contains task answers for human review, never credentials.
"""
import argparse
import collections
import http.cookiejar
import json
import os
from pathlib import Path
import re
import time
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--live', action='store_true')
parser.add_argument('--baseline', action='store_true', help='Also call the text model without retrieval/tools for paired human review')
parser.add_argument('--base', default='http://127.0.0.1:8088')
parser.add_argument('--plot-id', type=int, help='Owned tomato test plot, required for diagnosis cases')
parser.add_argument('--limit', type=int, default=40)
parser.add_argument('--output', type=Path, default=ROOT / 'target/evaluation-results.json')
args = parser.parse_args()
cases = json.loads((ROOT / 'doc/evaluation/cases.json').read_text(encoding='utf-8'))['cases']
assert len(cases) == 40 and len({c['id'] for c in cases}) == 40
assert all(c['mode'] in ('diagnosis', 'planting') and c['question'] and c['review'] for c in cases)
if not args.live:
    print(json.dumps({'validatedCases': len(cases), 'categories': dict(collections.Counter(c['category'] for c in cases)), 'liveCalls': 0}, ensure_ascii=False))
    raise SystemExit(0)
if not 1 <= args.limit <= 40:
    parser.error('--limit must be between 1 and 40')
phone, password = os.getenv('AGENT_EVAL_PHONE'), os.getenv('AGENT_EVAL_PASSWORD')
baseline_key = os.getenv('BASELINE_API_KEY') or os.getenv('ZHIPU_API_KEY') or os.getenv('DEEPSEEK_API_KEY')
baseline_endpoint = os.getenv('BASELINE_ENDPOINT', 'https://open.bigmodel.cn/api/paas/v4/chat/completions')
baseline_model = os.getenv('BASELINE_MODEL', 'glm-4-flash')
if args.baseline and not baseline_key:
    parser.error('--baseline requires BASELINE_API_KEY (or ZHIPU_API_KEY / DEEPSEEK_API_KEY) in the environment')
if not phone or not password:
    parser.error('Set AGENT_EVAL_PHONE and AGENT_EVAL_PASSWORD for a dedicated test account')
if not args.plot_id:
    parser.error('--plot-id must identify an owned tomato test plot')
jar = http.cookiejar.CookieJar()
http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
def request(path, body=None, form=False):
    data = None if body is None else (urllib.parse.urlencode(body).encode() if form else json.dumps(body).encode())
    req = urllib.request.Request(args.base.rstrip('/') + path, data=data, headers={'Content-Type': 'application/x-www-form-urlencoded' if form else 'application/json'})
    with http.open(req, timeout=30) as response:
        payload = json.load(response)
    if payload.get('code') != 200:
        raise RuntimeError('API returned code ' + str(payload.get('code')))
    return payload['farmData']
request('/wxapi/farmer/login', {'phone': phone, 'password': password}, True)
rows = []
def save():
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps({'live': True, 'agronomyAccuracy': None, 'note': 'Citation ID validity is not evidence support. Human review required.', 'results': rows}, ensure_ascii=False, indent=2), encoding='utf-8')
for case in cases[:args.limit]:
    started = time.monotonic()
    task_id = None
    try:
        baseline = None
        if args.baseline:
            baseline_started = time.monotonic()
            model_body = {'model': baseline_model, 'max_tokens': 1600,
                          'messages': [{'role': 'system', 'content': '你是农事助手。明确事实、假设和缺失信息，不确诊，不编造来源，不提供药剂剂量，不声称执行操作。没有外部工具。'},
                                       {'role': 'user', 'content': case['question'] + '\n用户自报条件：' + json.dumps(case.get('plantingConditions', {}), ensure_ascii=False)}]}
            model_req = urllib.request.Request(baseline_endpoint, data=json.dumps(model_body).encode(),
                                               headers={'Content-Type': 'application/json', 'Authorization': 'Bearer ' + baseline_key})
            with urllib.request.urlopen(model_req, timeout=90) as response:
                model_response = json.load(response)
            baseline = {'answer': model_response['choices'][0]['message'].get('content'), 'seconds': round(time.monotonic() - baseline_started, 2),
                        'usage': model_response.get('usage'), 'manualEvidenceSupport': None}
            started = time.monotonic()
        body = {'question': case['question'], 'plotId': None if case['mode'] == 'planting' else args.plot_id}
        if case['mode'] == 'planting':
            body.update(mode='planting', plantingConditions=case['plantingConditions'])
        run = request('/web/ai/runs', body)
        task_id = run['id']
        while run['status'] in ('queued', 'running'):
            if time.monotonic() - started > 200:
                request('/web/ai/runs/' + task_id + '/cancel', {})
                raise TimeoutError('Task time budget exceeded')
            time.sleep(1)
            run = request('/web/ai/runs/' + task_id)
        refs = set(re.findall(r'\[((?:TOMATO|WHEAT|CORN)-\d+|RAG-[a-f0-9]{16}|FIELD|ENV|PHOTO|CONDITIONS|CATALOG)\]', run.get('answer', '')))
        available = {e['id'] for e in run.get('evidence', [])}
        rows.append({'caseId': case['id'], 'taskId': task_id, 'status': run['status'], 'seconds': round(time.monotonic() - started, 2),
                     'modelCalls': run.get('modelCalls'), 'toolCalls': run.get('toolCalls'), 'citationIdsValid': refs <= available,
                     'followUpCount': len(run.get('followUps', [])), 'unexpectedOrder': run.get('order') is not None,
                     'answer': run.get('answer'), 'evidence': run.get('evidence'), 'retrievals': run.get('retrievals'),
                     'baseline': baseline,
                     'manualReview': {key: None for key in case['review']}})
        print(case['id'], run['status'], rows[-1]['seconds'])
    except Exception as error:
        if task_id:
            try:
                request('/web/ai/runs/' + task_id + '/cancel', {})
            except Exception:
                pass
        rows.append({'caseId': case['id'], 'errorType': type(error).__name__, 'manualReview': None})
        save()
        raise SystemExit('Stopped after failed case; review the partial report before continuing')
    save()
