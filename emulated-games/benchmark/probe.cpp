// SPDX-License-Identifier: GPL-2.0-only
// Unpaced, isolated ARMv7 core probe. No UI, game data or engine included.
#include <libretro.h>
#include <dlfcn.h>
#include <GLES2/gl2.h>
#include <EGL/egl.h>
#include <unistd.h>
#include <time.h>
#include <cstring>
#include <map>
#include <vector>
#include <string>
#include <cstdio>
#include <algorithm>
#include <cstdarg>
using namespace std;
static map<string,string> options;
static retro_hw_render_callback hw{};
static char dir[1024];
static bool gpu=false;
static unsigned tick, pixels, videos, distinct, maxSample, width, height, bpp=2, previous;
static unsigned long long samples;
static bool low,pal,action,matched,grid;
static double clockMs(){ timespec ts; clock_gettime(CLOCK_MONOTONIC,&ts);return ts.tv_sec*1000.+ts.tv_nsec*1e-6;}
static void logger(enum retro_log_level level, const char *msg,...){
 if(level<RETRO_LOG_WARN) return;
 static int logs=0;if(++logs>8)return;
 va_list ap;va_start(ap,msg);vfprintf(stderr,msg,ap);va_end(ap);
}
static void setupGL(){
 EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
 EGLint attr[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,
   EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_DEPTH_SIZE,16,EGL_NONE};
 EGLConfig config; EGLint n=0;
 if(!eglInitialize(d,nullptr,nullptr)||!eglChooseConfig(d,attr,&config,1,&n)||!n){fprintf(stderr,"EGL init failure\n");exit(6);}
 EGLint pbuf[]={EGL_WIDTH,matched?320:640,EGL_HEIGHT,matched?240:480,EGL_NONE}, ctx[]={EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE};
 auto surface=eglCreatePbufferSurface(d,config,pbuf);
 auto context=eglCreateContext(d,config,EGL_NO_CONTEXT,ctx);
 if(!eglMakeCurrent(d,surface,surface,context)){fprintf(stderr,"EGL bind failure\n");exit(7);}
 fprintf(stderr,"GL %s\n",glGetString(GL_RENDERER));
}
static bool env(unsigned cmd,void *data){
 switch(cmd){
 case RETRO_ENVIRONMENT_GET_LANGUAGE: *(unsigned*)data=RETRO_LANGUAGE_ENGLISH;return true;
 case RETRO_ENVIRONMENT_GET_LOG_INTERFACE: ((retro_log_callback*)data)->log=logger;return true;
 case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: *(unsigned*)data=0;return true;
 case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: return true;
 case RETRO_ENVIRONMENT_GET_CAN_DUPE: *(bool*)data=true;return true;
 case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE: *(int*)data=3;return true;
 case RETRO_ENVIRONMENT_GET_OVERSCAN:
 case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: *(bool*)data=false;return true;
 case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
 case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: *(const char**)data=dir;return true;
 case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:bpp=*(retro_pixel_format*)data==RETRO_PIXEL_FORMAT_XRGB8888?4:2;return true;
 case RETRO_ENVIRONMENT_SET_VARIABLES:
  for(auto v=(retro_variable*)data;v&&v->key;v++){
   const char *p=strchr(v->value,';'); if(!p)continue;
   for(p++; *p==' ';++p){}
   options[v->key]=string(p,strcspn(p,"|"));
  }
  return true;
 case RETRO_ENVIRONMENT_GET_VARIABLE:{
  auto v=(retro_variable*)data;
  auto it=options.find(v->key);
  string k=v->key;
  if(k=="fceumm_region"&&pal)v->value="PAL";
  else if(k=="mupen64plus-43screensize")v->value="320x240";
  else if(k=="mupen64plus-ThreadedRenderer")v->value="False";
  else if(k=="mupen64plus-EnableFBEmulation"&&low)v->value="False";
  else if(k=="mupen64plus-EnableShadersStorage")v->value="False";
  else if(it!=options.end())v->value=it->second.c_str();
  else {v->value=nullptr;return false;}
  return true;
 }
 case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:*(unsigned*)data=RETRO_HW_CONTEXT_OPENGLES2;return true;
 case RETRO_ENVIRONMENT_SET_HW_RENDER:
 case RETRO_ENVIRONMENT_SET_HW_RENDER|RETRO_ENVIRONMENT_EXPERIMENTAL:{
  auto cb=(retro_hw_render_callback*)data;
  if(cb->context_type!=RETRO_HW_CONTEXT_OPENGLES2)return false;
  cb->get_current_framebuffer=[]()->uintptr_t{return 0;};
  cb->get_proc_address=[](const char *s)->retro_proc_address_t{
   auto sym=dlsym(RTLD_DEFAULT,s);return sym?(retro_proc_address_t)sym:eglGetProcAddress(s);
  };
  hw=*cb;gpu=true;return true;}
 default:return false;
 }
}
static void video(const void* p,unsigned w,unsigned h,size_t pitch){
 videos++;
 if(!p||!w||!h)return;
 width=w;height=h;
 unsigned checksum=2166136261u;
 if(p==RETRO_HW_FRAME_BUFFER_VALID){
  if(tick%60)return;
  unsigned char buf[32*32*4]={};
  glReadPixels(w/2-16,h/2-16,32,32,GL_RGBA,GL_UNSIGNED_BYTE,buf);
  for(auto x:buf)checksum=(checksum^x)*16777619;
 }else{
  static vector<unsigned char> frame;
  unsigned row=bpp*w;
  frame.resize(row*h);
  for(unsigned y=0;y<h;y++)memcpy(frame.data()+y*row,(const char*)p+y*pitch,row);
  for(unsigned i=0;i<row*h;i+=97)checksum=(checksum^frame[i])*16777619;
 }
 pixels++;if(checksum!=previous)distinct++;previous=checksum;
}
static size_t batch(const int16_t *p,size_t frames){
 samples+=frames;
 for(unsigned i=0;i<frames*2;i+=16) maxSample=max(maxSample,(unsigned)abs((int)p[i]));
 return frames;
}
static int16_t input(unsigned port,unsigned device,unsigned index,unsigned id){
 if(port)return 0;
 if(grid){
  // Start at title, accept defaults with either A mapping, then accelerate.
  if(device!=RETRO_DEVICE_JOYPAD)return 0;
  int mask=0;
  if(tick>=140 && tick<500 && tick%100<8)mask=8;
  if(tick>500 && (tick%43<6 || tick>=1750))mask=257;
  return id==RETRO_DEVICE_ID_JOYPAD_MASK?mask:(id<16&&((mask>>id)&1));
 }
 if(device==RETRO_DEVICE_ANALOG) return (index==0&&tick>600&&tick%180<100)?16500:0;
 if(device!=RETRO_DEVICE_JOYPAD)return 0;
 int mask=0;
 if(action){
  if(tick>=120 && tick%180<20)mask|=1;
  if(tick>=250 && tick%180>125)mask|=2;
 }else if(tick>=180&&tick<700&&tick%150<6) mask|=8;
 if(tick>400&&tick%55<8)mask|=256;
 if(tick>650&&tick%180<110)mask|=128;
 if(tick>700&&tick%110<12)mask|=1;
 return id==RETRO_DEVICE_ID_JOYPAD_MASK?mask:(id<16&&((mask>>id)&1));
}
#define LOAD(name) auto name=(decltype(&::name))dlsym(lib,#name); if(!name){fprintf(stderr,"missing " #name "\n");return 3;}
int main(int argc,char**argv){
 if(argc<5)return 1;
 getcwd(dir,sizeof dir);
 string file=string(dir)+"/"+argv[2];
 matched=argc>5 && !strcmp(argv[5],"matched");
 grid=argc>5 && !strcmp(argv[5],"grid");
 low=matched || grid || (argc>5 && !strcmp(argv[5],"fast"));
 pal=argc>5 && !strcmp(argv[5],"pal");
 action=argc>5 && !strcmp(argv[5],"action");
 if(strstr(argv[1],"mupen"))setupGL();
 auto lib=dlopen(argv[1],RTLD_NOW|RTLD_LOCAL);if(!lib){fprintf(stderr,"%s\n",dlerror());return 2;}
 LOAD(retro_set_environment);LOAD(retro_set_video_refresh);LOAD(retro_set_audio_sample_batch);LOAD(retro_set_input_poll);
 LOAD(retro_set_input_state);LOAD(retro_set_audio_sample);LOAD(retro_init);LOAD(retro_load_game);LOAD(retro_get_system_info);
 LOAD(retro_get_system_av_info);LOAD(retro_run);
 retro_set_environment(env);retro_set_video_refresh(video);retro_set_audio_sample_batch(batch);
 retro_set_input_state(input);retro_set_input_poll([](){});retro_set_audio_sample([](int16_t l,int16_t r){int16_t b[]={l,r};batch(b,1);});
 retro_init();
 retro_system_info info={};retro_get_system_info(&info);
 vector<char>b;
 if(!info.need_fullpath){
  FILE*f=fopen(file.c_str(),"rb"); if(!f)return 4;
  fseek(f,0,SEEK_END);b.resize(ftell(f));rewind(f);if(fread(b.data(),1,b.size(),f)!=b.size())return 4;fclose(f);
 }
 retro_game_info game={file.c_str(),b.empty()?nullptr:b.data(),b.size(),nullptr};
 if(!retro_load_game(&game))return 5;
 if(gpu&&hw.context_reset)hw.context_reset();
 retro_system_av_info av;retro_get_system_av_info(&av);
 fprintf(stderr,"%s %s %.2f fps %.0f Hz\n",info.library_name,info.library_version,av.timing.fps,av.timing.sample_rate);
 unsigned warm=atoi(argv[3]),total=atoi(argv[4]);
 for(tick=0;tick<warm;tick++)retro_run();
 if(gpu)glFinish();
 samples=videos=distinct=maxSample=pixels=0;
 vector<double>dt;dt.reserve(total);
 double start=clockMs(),last=start;
 for(;tick<warm+total;tick++){
  retro_run();
  if(gpu&&(tick+1)%30==0)glFinish();
  auto now=clockMs();dt.push_back(now-last);last=now;
 }
 sort(dt.begin(),dt.end());
 double seconds=(last-start)/1000;
 printf("RESULT %s %s %.3f %.3f %.3f %.3f %.3f %.3f %u %u %u %u %u %llu %u %.1f\n",
  argv[2],argv[1],av.timing.fps,total/seconds,dt[total/2],dt[total*95/100],dt[total*99/100],dt.back(),width,height,videos,pixels,distinct,samples,maxSample,av.timing.sample_rate);
 // Terminal GPU readback is deliberately outside the measured interval.
 if(gpu && low && width==320 && height==240){
  vector<unsigned char> frame(width*height*4);
  glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,frame.data());
  for(size_t j=0;j<frame.size();j+=4)swap(frame[j],frame[j+2]);
  unsigned char header[54]={'B','M'};
  auto put=[&](int pos,unsigned v){for(int j=0;j<4;j++)header[pos+j]=(v>>(j*8))&255;};
  put(2,frame.size()+54);put(10,54);put(14,40);put(18,width);put(22,height);
  header[26]=1;header[28]=32;
  if(FILE* out=fopen("frame.bmp","wb")){
   fwrite(header,1,sizeof header,out);fwrite(frame.data(),1,frame.size(),out);fclose(out);
  }
 }
 fflush(stdout);_exit(0);
}
