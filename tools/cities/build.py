"""Build the offline station-to-city lookup. Inputs: station_name.js and 100000_full_city.json."""
import sys
import json
from pathlib import Path
from collections import Counter
from shapely.geometry import Point, shape
from shapely.strtree import STRtree

assets = Path(__file__).resolve().parents[2] / 'app/src/main/assets'
def lines(filename):
    for row in (assets / filename).read_text().splitlines():
        yield row.split('\t')

rail = {a[1]:a[7] for raw in Path(sys.argv[1]).read_text().split('@')[1:]
        if len(a:=raw.split('|'))>=8 and a[7].strip()}
stations = {a[0]:a[2].removesuffix('市') for a in lines('stations.tsv')}
points = {name:Point(float(lon),float(lat)) for name,lat,lon in lines('points.tsv')}
calls = {field.split(',')[0] for row in lines('services.tsv') for field in row[2:]}
features=json.loads(Path(sys.argv[2]).read_text())['features']
places = []
polys = []
municipal = {11:'北京',12:'天津',31:'上海',50:'重庆',81:'香港',82:'澳门'}
for f in features:
    p = f['properties']
    if not p['name'] or not f.get('geometry'):
        continue
    places.append(municipal.get(int(str(p['adcode'])[:2]),p['name'].removesuffix('市')))
    polys.append(shape(f['geometry']))
index=STRtree(polys)
counts=Counter()
lookup={}
names = points.keys() | stations.keys() | calls
for name in sorted(names):
    if name in rail:
        city=rail[name]
        counts['rail']+=1
    elif name in stations:
        city=stations[name]
        counts['stations']+=1
    elif name in points:
        pt=points[name]
        i=index.nearest(pt)
        if polys[i].distance(pt)>.005:
            print("unresolved",name,pt,places[i])
            continue
        city=places[i]
        counts['location']+=1
    else:
        print('missing coordinates', name)
        continue
    lookup[name]=city
if names - lookup.keys():
    raise SystemExit("Resolve the missing cities before regenerating cities.tsv")
print(len(lookup),counts)
(assets/'cities.tsv').write_text(''.join(f'{k}\t{v}\n' for k,v in lookup.items()))
