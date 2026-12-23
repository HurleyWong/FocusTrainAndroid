"""Extract mapped rail lines and classified roads from a sorted OSM PBF."""
import osmium as osm
import struct, time, sys, os
from pathlib import Path
# Only keep minor urban connectors near a selectable terminal.
near=set()
for line in open('stations.tsv'):
    lat,lon=map(float,line.split('\t')[6:8])
    for i in range(-1,2):
        for j in range(-1,2): near.add((int(lat*10)+i,int(lon*10)+j))
roadtypes=['motorway','trunk','primary','secondary','tertiary']
roads=roadtypes+[t+'_link' for t in roadtypes]
filtering=osm.filter.TagFilter(('railway','rail'),*[('highway',t) for t in roads])
source=osm.FileProcessor(sys.argv[1],osm.osm.NODE|osm.osm.WAY).with_locations('sparse_mem_array').with_filter(filtering)
count=[0,0]
raw=[open(k+'.raw','wb',2**20) for k in ('rail','roads')]
pack=struct.Struct('<qii').pack
header=struct.Struct('<iiii').pack
print(time.ctime(),'reading',flush=True)
for way in source:
    if not way.is_way() or len(way.nodes)<2: continue
    tags=way.tags
    if tags.get('area')=='yes':continue
    if tags.get('railway')=='rail':
        n=0
        speed=tags.get('maxspeed','')
        fast=tags.get('highspeed')=='yes' or (speed.isdigit() and int(speed)>=200)
        # Penalize non-through tracks, preserving useful junctions at station throats.
        cost=70 if fast else 112
        if tags.get('usage') in ('industrial','military','tourism'): cost=400
        if tags.get('service') in ('yard','siding','spur'):cost=600
        oneway=0
        second=0
    else:
        n=1
        road=tags.get('highway','')
        if road not in roads or tags.get('access') in ('private','no'):continue
        category=roads.index(road)%5
        if category==4:
            loc=way.nodes[0].location
            if not loc.valid() or (int(loc.lat*10),int(loc.lon*10)) not in near:continue
        val=tags.get('oneway','')
        oneway=1 if val in ('yes','1','true') or (val=='' and (category==0 or tags.get('junction')=='roundabout')) else -1 if val=='-1' else 0
        cost=[70,90,108,136,167][category] if tags.get('motor_vehicle')!='no' else 0
        second=0 if category==0 or tags.get('motorroad')=='yes' or tags.get('bicycle')=='no' or tags.get('motorcycle')=='no' else [0,120,100,101,106][category]
        if not cost and not second:continue
    try:
        data=b''.join(pack(nd.ref,nd.location.y,nd.location.x) for nd in way.nodes)
    except osm.InvalidLocationError:continue
    raw[n].write(header(len(way.nodes),cost,second,oneway))
    raw[n].write(data)
    count[n]+=1
    if sum(count)%100000==0: print(time.ctime(),count,flush=True)
for f in raw:f.close()
print(time.ctime(),count,flush=True)
