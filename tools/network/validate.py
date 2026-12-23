"""Connectivity and integrity checks over every packed edge and directed station pair."""
import numpy as np, struct, sys, math
from scipy.sparse import csr_matrix
from scipy.sparse.csgraph import connected_components
from collections import Counter
stations=[s.strip().split('\t') for s in open("stations.tsv")]
for mode in (sys.argv[1:] or [0,1,2]):
    path=f'graph{mode}.bin'
    f=open(path,'rb')
    _,v,e,s=struct.unpack(">4i",f.read(16))
    assert s==len(stations)
    ids=np.frombuffer(f.read(4*s),'>i4')
    print(path,v,e,s)
    a,b=[],[]
    coords={}
    for i in range(e):
        u,w,c,n=struct.unpack(">4i",f.read(16))
        assert 0<=u<v and 0<=w<v and c!=0
        a.append(u);b.append(w)
        if c<0:a.append(w);b.append(u)
        buf=f.read(n)
        p=[0,0]
        value=shift=index=0
        for m in buf:
            value |= (m & 127)<<shift
            if m>127:
                shift+=7
                continue
            p[index%2]+=(value>>1)^-(value&1)
            value=shift=0
            index+=1
            if index==2: assert coords.setdefault(u,tuple(p))==tuple(p)
        assert index>=4 and index%2==0 and not shift
        assert coords.setdefault(w,tuple(p))==tuple(p)
    assert not f.read(1)
    g=csr_matrix((np.ones(len(a)),(a,b)),shape=(v,v))
    _,labels=connected_components(g,directed=True,connection="strong")
    groups=Counter(labels[i] for i in ids if i>=0)
    print("SCC",groups.most_common(10))
    print("unsnapped",[s[0] for s,i in zip(stations,ids) if i<0])
    print("small components",[s[0] for s,i in zip(stations,ids) if i>=0 and groups[labels[i]]<20])
    print("duplicated nodes",[[s[0] for s,i in zip(stations,ids) if i==k] for k,num in Counter(ids).items() if num>1 and k>=0])
    from scipy.sparse.csgraph import breadth_first_order
    available=0
    for i in ids:
        if i<0:continue
        reachable=np.zeros(v,dtype=bool)
        reachable[breadth_first_order(g,i,directed=True,return_predecessors=False)]=True
        available+=np.count_nonzero(reachable[ids]&(ids>=0)&(ids!=i))
    print("reachable",available, "of",s*(s-1),flush=True)
