import json
import sys
from collections import Counter
from pathlib import Path
import xml.etree.ElementTree as E
for value in sys.argv[1:]:
    path = Path(value)
    if not path.exists():
        print(json.dumps({'file': str(path), 'exists': False, 'attempts': 0}))
        continue
    root = E.parse(path).getroot()
    histories = {(e.get('name'), e.get('file')): list(e.findall('attempt')) for e in root.findall('attempt-history')}
    totals = Counter()
    tests = []
    for test in root.findall('test'):
        attempts = histories.get((test.get('name'), test.get('file'))) or [test]
        counts = Counter(a.get('success', 'unknown') for a in attempts)
        totals.update(counts)
        tests.append({'name': test.get('name'), 'final_success': test.get('success'), 'attempts': len(attempts), 'green': counts['true'], 'red': counts['false'], 'unknown': counts['unknown']})
    print(json.dumps({'file': str(path), 'exists': True, 'test_count': len(tests), 'final_green': sum(t['final_success'] == 'true' for t in tests), 'final_red': sum(t['final_success'] == 'false' for t in tests), 'attempts': sum(t['attempts'] for t in tests), 'green_attempts': totals['true'], 'red_attempts': totals['false'], 'unknown_attempts': totals['unknown'], 'buildrule_failures': sum(b.get('success') == 'false' for b in root.findall('buildrule')), 'tests': tests}, indent=2))
