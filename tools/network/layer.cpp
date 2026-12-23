// Split main-line geometry into half-degree tiles. The overview layer is independent of the route.
#define main compile_routes
#include "build.cpp"
#undef main
int main(){
 map<int,vector<int16_t>> tiles;
 for(auto name:{"rail.raw","roads.raw"}){
  int fd=open(name,O_RDONLY);
  struct stat st;fstat(fd,&st);
  auto mem=(char*)mmap(nullptr,st.st_size,PROT_READ,MAP_PRIVATE,fd,0);
  auto ptr=mem;
  mode=(name[0]=='r'&&name[1]=='a')?0:1;
  while(ptr<mem+st.st_size){
    Header h=*(Header*)ptr;ptr+=sizeof(Header);
    Node* nodes=(Node*)ptr;ptr+=sizeof(Node)*h.n;
    if(!valid(nodes,h.n)||h.cost==0||h.cost>(mode?90:112))continue;
    vector<P> path;
    for(int i=0;i<h.n;i++)path.push_back(nodes[i].p);
    vector<P> line={path.front()};
    simplify(path,0,path.size()-1,line);
    int prev=-1;
    size_t count=0;
    for(size_t i=1;i<line.size();i++){
     auto a=line[i-1],b=line[i];
     int x=a.x/5000000,y=a.y/5000000;
     int tile=y*1000+x;
     auto &t=tiles[tile];
     auto add=[&](P p){
       t.push_back(round((p.x-x*5000000)/250.));
       t.push_back(round((p.y-y*5000000)/250.));
     };
     if(tile!=prev || abs(t[count])>=30000){
       count=t.size();t.push_back(mode==0?-1:1);add(a);prev=tile;
     }
     t[count]+=mode==0?-1:1;
     add(b);
    }
  }
  munmap(mem,st.st_size);
 }
 put(tiles.size());
 for(auto &tile:tiles){
  put(tile.first);put(tile.second.size());
  for(int16_t v:tile.second){
   uint16_t x=__builtin_bswap16((uint16_t)v);fwrite(&x,2,1,stdout);
  }
 }
}
