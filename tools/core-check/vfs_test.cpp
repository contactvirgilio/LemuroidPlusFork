#include "/tmp/up/vsrc/vfs/vfs.h"
#include "/tmp/up/vsrc/vfs/vfsinterfacenegotiation.h"
#include <fcntl.h>
#include <cassert>
#include <cstdio>
#include <cstring>
#include <filesystem>
using namespace libretrodroid;
int main(){ const char*real="/tmp/up/vt.bin";FILE*f=fopen(real,"wb");for(int i=0;i<100000;i++)fputc(i*7,f);fclose(f);
 auto fds=[]{int n=0;for(auto&e:std::filesystem::directory_iterator("/proc/self/fd")){(void)e;n++;}return n;};
 int before=fds();
 std::vector<VFSFile> v;v.emplace_back("/storage/Game (USA).chd",open(real,O_RDONLY));VFS::getInstance().initialize(std::move(v));int mid=fds();
 for(unsigned want=1;want<=5;want++){retro_vfs_interface_info i{want,nullptr};bool ok=negotiateVFSInterface(&i,true,VFS::SUPPORTED_VERSION,VFS::getInterface());printf("core asks v%u: %s v%u\n",want,ok?"gets":"refused",i.required_interface_version);assert(ok==(want<=4));}
 auto*i=VFS::getInterface();assert(i->stat&&i->mkdir&&i->opendir&&i->readdir&&i->dirent_get_name&&i->dirent_is_dir&&i->closedir);
 for(const char*p:{"/storage/Game (USA).chd","/storage//Game (USA).chd"})for(int k=0;k<50;k++){auto*h=i->open(p,RETRO_VFS_FILE_ACCESS_READ,0);assert(h);assert(i->size(h)==100000);unsigned char b[10];assert(i->seek(h,500,RETRO_VFS_SEEK_POSITION_START)>=0);assert(i->read(h,b,10)==10);for(int j=0;j<10;j++)assert(b[j]==(unsigned char)((500+j)*7));assert(i->close(h)==0);}
 int64_t s=0;assert(VFS::stat64("/storage/Game (USA).chd",&s)&1);assert(s==100000);assert(!VFS::stat64("/storage/none",&s));int32_t t=0;assert(i->stat("/storage/Game (USA).chd",&t)==1&&t==100000);assert(!i->open("/storage/none",1,0));
 assert(VFS::stat64("/tmp/up",&s)&2);auto*d=i->opendir("/tmp/up/old",false);assert(d);int n=0;while(i->readdir(d))n++;i->closedir(d);assert(n>10);
 assert(fds()==mid);VFS::getInstance().deinitialize();assert(fds()==before);puts("files, folders, sizes right; nothing left open");}
