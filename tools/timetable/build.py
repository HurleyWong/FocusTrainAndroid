"""Run from a GTFS directory containing checked/*.json from 12306 train search."""
from collections import defaultdict, Counter
import csv
import json
from pathlib import Path
import sys

day = sys.argv[1]
assets = Path(__file__).resolve().parents[2] / 'app/src/main/assets'

def records(file):
    with open(file + '.txt', encoding='utf-8-sig') as f:
        yield from csv.DictReader(f)

def minutes(time):
    h, m, _ = map(int, time.split(':'))
    return h * 60 + m

verified = {(row['train_no'], row['station_train_code']): row
            for file in Path('checked').glob('*.json')
            for row in json.loads(file.read_bytes()).get('data') or []
            if row['date'] == day}
names = {r['stop_id']: r['stop_name'] for r in records('stops')}
valid = {r['service_id'] for r in records('calendar_dates')
         if r['exception_type'] == '1' and r['date'] == day}
calls = defaultdict(list)
for r in records('stop_times'):
    calls[r['trip_id']].append((int(r['stop_sequence']), names[r['stop_id']],
                                minutes(r['arrival_time']), minutes(r['departure_time'])))
stations = (assets / 'stations.tsv').read_text().splitlines()
selectable = {line.split('\t')[0] for line in stations}
rows = {}
for trip in records('trips'):
    num, key = trip['trip_short_name'], trip['trip_id']
    official = verified.get((key, num))
    if not official or trip['service_id'] not in valid:
        continue
    stops = sorted(calls[key])
    if (official['from_station'], official['to_station'], int(official['total_num'])) != (
            stops[0][1], stops[-1][1], len(stops)):
        continue
    if len({name for _,name,_,_ in stops} & selectable) < 2:
        continue
    # Midnight dwell times may have the departure's day on both fields.
    # Terminal arrival/departure placeholders are not passenger times.
    for i, (seq, name, arr, dep) in enumerate(stops):
        if i == 0:
            arr = dep
        elif i == len(stops) - 1:
            dep = arr
        elif arr > dep and stops[i-1][3] < arr - 1440 <= dep:
            arr -= 1440
        stops[i] = (seq, name, arr, dep)
    if any(a[3] >= b[2] or b[2] > b[3] for a,b in zip(stops,stops[1:])):
        print('Skipped inconsistent times:', num)
        continue
    rows[num] = '\t'.join([num, key] + [f'{name},{arr},{dep}' for _,name,arr,dep in stops])
print(len(verified), len(rows), Counter(n[0] for n in rows))
assert rows and 'G7541' in rows
(assets / 'services.tsv').write_text('\n'.join([f'{day[:4]}-{day[4:6]}-{day[6:]}'] + sorted(rows.values()))+'\n')
ids = {v:k for k,v in names.items()}
with (assets / 'stations.tsv').open('w') as file:
    for line in stations:
        parts = line.split('\t')
        if parts[0] in ids:
            parts[1] = ids[parts[0]]
        print(*parts,sep='\t',file=file)
