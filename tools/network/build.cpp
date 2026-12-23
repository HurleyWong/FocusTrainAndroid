// Build a compact subnetwork of continuous OSM ways between the application's terminals.
// clang++ -std=c++17 -O3 build.cpp -o build
#include <algorithm>
#include <atomic>
#include <cassert>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <iostream>
#include <map>
#include <queue>
#include <sstream>
#include <string>
#include <thread>
#include <unordered_map>
#include <vector>
#include <sys/mman.h>
#include <sys/stat.h>
#include <fcntl.h>
using namespace std;
struct P {int y,x;};
struct Node {int64_t id;P p;};
struct Header {int n,cost,slow,dir;};
struct Arc {int to,cost,ref;};
struct Edge {Node *a,*b; int u,v,cost,dir;};
struct Stop {string name;P p;double gap=1e9;int64_t id=-1;int vertex=-1;};
double scale(P p){return cos(p.y*(3.14159265359/1800000000.));}
double dist(P a,P b){double x=(double(a.x)-b.x)*scale(a),y=a.y-b.y;return sqrt(x*x+y*y)*.011119508;}
int cell(P p){return (p.y/1000000)*2000+p.x/1000000;}
bool valid(Node* a,int n){
 for(int i=0;i<n;i++){
  const auto p=a[i].p;
  // Missing node coordinates in an extract may use the OSM invalid-location sentinel.
  if(p.x<650000000||p.x>1450000000||p.y<80000000||p.y>580000000)return false;
  if(i>0 && dist(a[i-1].p,p)>35000)return false;
 }
 return true;
}
int mode;
vector<Stop> stations;
unordered_map<int,vector<int>> grid;
vector<Edge> edges;
vector<vector<Arc>> graph;
vector<int> component;
int root(int i){return component[i]<0?i:component[i]=root(component[i]);}
void join(int x,int y){
 x=root(x);y=root(y);if(x==y)return;
 if(component[x]>component[y])swap(x,y);
 component[x]+=component[y];component[y]=x;
}
vector<char> used;
void routes(int src, vector<char>& chosen){
 if(stations[src].vertex<0)return;
 int start=stations[src].vertex;
 // Retain only the traversed arcs on each terminal-to-terminal shortest path.
 int limit=2000000000;
 using Q=pair<int,int>;
 priority_queue<Q,vector<Q>,greater<Q>> q;
 vector<int> score(graph.size(),INT32_MAX),prev(graph.size(),-1);
 score[start]=0;q.push({0,start});
 while(!q.empty()){
  auto [d,u]=q.top();q.pop();
  if(d!=score[u])continue;
  for(auto e:graph[u]){
   int64_t n=int64_t(d)+e.cost;
   if(n>limit||n>=score[e.to])continue;
   score[e.to]=n;prev[e.to]=e.ref;q.push({int(n),e.to});
  }
 }
 for(auto &s:stations)if(s.vertex>=0){
  int u=s.vertex;assert(score[start]==0);
  while(prev[u]>=0){
   int i=prev[u];chosen[i]=1;prev[u]=-1;
   auto& e=edges[i];
   u=u==e.v?e.u:e.v;
  }
 }
}
void put(int n){uint32_t value=__builtin_bswap32(uint32_t(n));fwrite(&value,4,1,stdout);}
void delta(int n,vector<uint8_t>& out){
 uint32_t u=(uint32_t(n)<<1)^uint32_t(n>>31);
 while(u>=128){out.push_back((u&127)|128);u>>=7;}
 out.push_back(u);
}
void simplify(const vector<P>& pts,int i,int j,vector<P>& out){
 if(j<=i+1){out.push_back(pts[j]);return;}
 auto a=pts[i],b=pts[j];
 double k=scale(a),dx=(b.x-a.x)*k,dy=b.y-a.y,den=max(1.,dx*dx+dy*dy);
 double best=pow((mode==0?12:28)/.011119508,2);
 int chosen=-1;
 for(int m=i+1;m<j;m++){
  double x=(pts[m].x-a.x)*k,y=pts[m].y-a.y;
  double t=clamp((x*dx+y*dy)/den,0.,1.);
  x-=dx*t;y-=dy*t;
  if(x*x+y*y>best){best=x*x+y*y;chosen=m;}
 }
 if(chosen<0)out.push_back(pts[j]);
 else {simplify(pts,i,chosen,out);simplify(pts,chosen,j,out);}
}
void output(){
 vector<vector<int>> adj(graph.size());
 vector<bool> terminal(graph.size());
 for(auto&s:stations)if(s.vertex>=0)terminal[s.vertex]=true;
 for(int i=0;i<edges.size();i++)if(used[i]){
  auto&e=edges[i];
  adj[e.u].push_back(i);adj[e.v].push_back(i);
 }
 // Only suppress degree-two vertices when both edges can be traversed in the same direction.
 auto direction=[](int idx,int v){auto&e=edges[idx];return e.u==v?e.dir:-e.dir;};
 vector<int> index(graph.size(),-1);
 int n=0,count=0;
 for(int i=0;i<adj.size();i++){
  auto&a=adj[i];
  if(a.empty())continue;
  if(!terminal[i]&&a.size()==2&&direction(a[0],i)==-direction(a[1],i))continue;
  index[i]=n++;count+=a.size();
 }
 put(0x46545232);put(n);put(count/2);put(stations.size());
 for(auto&s:stations)put(s.vertex<0?-1:index[s.vertex]);
 int written=0;long long points=0;
 for(int start=0;start<adj.size();start++)if(index[start]>=0){
  for(int id:adj[start])if(used[id]){
   vector<P> pts;
   int dir=direction(id,start),u=start,cost=0;
   while(true){
    assert(used[id]);used[id]=false;
    auto&e=edges[id];cost+=e.cost;
    int inc=u==e.u?1:-1;
    Node *a=inc==1?e.a:e.b,*b=inc==1?e.b:e.a;
    if(pts.empty())pts.push_back(a->p);
    else assert(pts.back().x==a->p.x&&pts.back().y==a->p.y);
    for(auto p=a;p!=b;){p+=inc;pts.push_back(p->p);}
    u=u==e.u?e.v:e.u;
    if(index[u]>=0)break;
    id=adj[u][0]==id?adj[u][1]:adj[u][0];
   }
   if(dir<0)reverse(pts.begin(),pts.end());
   vector<P> line={pts.front()};simplify(pts,0,pts.size()-1,line);
   vector<uint8_t> buf;int y=0,x=0;
   for(auto p:line){
    int a=round(p.y/100.),b=round(p.x/100.);
    delta(a-y,buf);delta(b-x,buf);y=a;x=b;
   }
   put(index[dir<0?u:start]);put(index[dir<0?start:u]);put(dir==0?-cost:cost);
   put(buf.size());fwrite(buf.data(),1,buf.size(),stdout);
   points+=line.size();written++;
  }
 }
 assert(written==count/2);
 cerr<<n<<" compressed nodes, "<<written<<" links, "<<points<<" shape points\n";
}
int main(int argc,char**argv){
 mode=atoi(argv[1]);
 string line;
 ifstream in("stations.tsv");
 while(getline(in,line)){
  stringstream ss(line);string s,name;
  getline(ss,name,'\t');for(int i=1;i<6;i++)getline(ss,s,'\t');
  double lat,lon;int estimate;ss>>lat>>lon>>estimate;
  P p{int(round(lat*1e7)),int(round(lon*1e7))};
  int id=stations.size();stations.push_back({name,p});
  if(estimate)continue;
  for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)grid[cell(p)+x*2000+y].push_back(id);
 }
 int fd=open(mode?"roads.raw":"rail.raw",O_RDONLY);
 struct stat st; fstat(fd,&st);
 auto mem=(char*)mmap(nullptr,st.st_size,PROT_READ,MAP_PRIVATE,fd,0);
 assert(mem!=MAP_FAILED);
 auto scan=[&](auto visit){
  char*ptr=mem;
  while(ptr<mem+st.st_size){
   auto h=*(Header*)ptr;ptr+=sizeof(Header);
   Node*a=(Node*)ptr;ptr+=sizeof(Node)*h.n;
   if(mode==2)h.cost=h.slow;
   if(h.cost && valid(a,h.n))visit(a,h);
  }
  assert(ptr==mem+st.st_size);
 };
 vector<int64_t> ids;
 scan([&](Node*a,Header h){
  ids.push_back(a[0].id);ids.push_back(a[h.n-1].id);
  for(int i=0;i<h.n;i++)ids.push_back(a[i].id);
 });
 sort(ids.begin(),ids.end());
 unordered_map<int64_t,int> keys;
 int64_t last=0;
 for(size_t i=1;i<ids.size();i++)if(ids[i]==ids[i-1]&&ids[i]!=last){
  int k=keys.size();keys.emplace(ids[i],k);
  last=ids[i];
 }
 vector<int64_t>().swap(ids);
 component.assign(keys.size(),-1);
 scan([&](Node*a,Header h){
  int u=keys.at(a[0].id);
  for(int i=1;i<h.n;i++){
   auto it=keys.find(a[i].id);if(it!=keys.end())join(u,it->second);
  }
 });
 cerr<<"Original junctions "<<keys.size()<<" largest component "<<-*min_element(component.begin(),component.end())<<"\n";
 // Directed roads: avoid snapping to a one-way stub without an exit or an entrance.
 vector<int> scc(keys.size(),0),sizes;
 if(mode!=0){
  vector<vector<int>> next(keys.size()),prev(keys.size());
  scan([&](Node*a,Header h){
   int u=keys.at(a[0].id);
   for(int i=1;i<h.n;i++){
    auto it=keys.find(a[i].id);if(it==keys.end())continue;
    int v=it->second;
    if(h.dir>=0){next[u].push_back(v);prev[v].push_back(u);}
    if(h.dir<=0){next[v].push_back(u);prev[u].push_back(v);}
    u=v;
   }
  });
  vector<int> visit(keys.size()),order,stack;
  for(int k=0;k<keys.size();k++)if(!visit[k]){
   stack.push_back(k);
   while(!stack.empty()){
    int v=stack.back();stack.pop_back();
    if(v<0){order.push_back(~v);continue;}
    if(visit[v])continue;
    visit[v]=1;stack.push_back(~v);
    for(int w:next[v])if(!visit[w])stack.push_back(w);
   }
  }
  reverse(order.begin(),order.end());
  for(int k:order)if(visit[k]){
   int count=0;stack.push_back(k);
   while(!stack.empty()){
    int v=stack.back();stack.pop_back();
    if(!visit[v])continue;
    visit[v]=0;scc[v]=sizes.size();count++;
    for(int w:prev[v])if(visit[w])stack.push_back(w);
   }
   sizes.push_back(count);
  }
  cerr<<"Largest strongly connected road component "<<*max_element(sizes.begin(),sizes.end())<<"\n";
 }
 scan([&](Node*a,Header h){
  int u=keys.at(a[0].id);
  int size=-component[root(u)];
  if(size<((a[0].p.y<205000000)?40:180))return;
  if(mode==0&&h.cost>150)return;
  int start=0;
  for(int j=1;j<h.n;j++){
    auto it=keys.find(a[j].id);if(it==keys.end())continue;
    int v=it->second;
    if(mode==0||(scc[u]==scc[v] && sizes[scc[u]]>1000)){
      for(int i=start;i<=j;i++){
       auto hit=grid.find(cell(a[i].p));if(hit==grid.end())continue;
       for(int idx:hit->second){
        auto&s=stations[idx];
        double d=dist(a[i].p,s.p);
        if(d<s.gap){s.gap=d;s.id=a[i].id;}
       }
      }
    }
    u=v;start=j;
  }
 });
 for(auto&s:stations){
  if(s.gap>(mode==0?2400:5000)){cerr<<"missing "<<s.name<<" "<<s.gap<<"\n";continue;}
  if(s.gap>800)cerr<<"gap "<<s.name<<" "<<s.gap<<"\n";
  int k=keys.size();s.vertex=keys.emplace(s.id,k).first->second;
 }
 graph.resize(keys.size());
 scan([&](Node*a,Header h){
  int u=keys.at(a[0].id),pos=0;
  double meters=0;
  for(int i=1;i<h.n;i++){
   meters+=dist(a[i-1].p,a[i].p);
   auto it=keys.find(a[i].id);if(it==keys.end())continue;
   int v=it->second,cost=max(1,int(round(meters*h.cost/10)));
   if(u!=v){assert(cost>0 && cost<100000000);
    int r=edges.size();
    edges.push_back({a+pos,a+i,u,v,cost,h.dir});
    if(h.dir>=0)graph[u].push_back({v,cost,r});
    if(h.dir<=0)graph[v].push_back({u,cost,r});
   }
   pos=i;u=v;meters=0;
  }
 });
 keys.clear();cerr<<"Running shortest paths "<<edges.size()<<" edges\n";
 atomic<int> next=0;
 vector<thread> pool;
 vector<vector<char>> selections(4,vector<char>(edges.size()));
 for(int i=0;i<selections.size();i++)pool.emplace_back([&,i](){
  while(true){
   int s=next++;if(s>=stations.size())break;
   if(s%100==0)cerr<<s<<"\n";
   routes(s,selections[i]);
  }
 });
 for(auto&t:pool)t.join();
 used=selections[0];
 for(auto&sel:selections)for(int i=0;i<used.size();i++)used[i]|=sel[i];
 output(); return 0;
}
