// SPDX-License-Identifier: GPL-2.0-only
// One private Android process, one matching libretro engine, one serial worker.
#include <jni.h>
#include <libretro.h>
#include <cstdint>
#include <cstring>
#include <cstdio>
#include <string>
#include <map>
#include <vector>
#include <algorithm>

namespace {
constexpr unsigned W=512,H=512;
static std::string file,dir;
static std::vector<uint8_t> rom;
static std::map<std::string,std::string> options;
static uint16_t* pixels;
static unsigned width,height,pad,format;
static int16_t audio[8192];
static unsigned count;
static bool valid,pal,point;
static int px,py;
static bool touching;

bool environment(unsigned cmd, void *data){
    switch(cmd){
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: *static_cast<unsigned*>(data)=0; return true;
        case RETRO_ENVIRONMENT_GET_LANGUAGE: *static_cast<unsigned*>(data)=RETRO_LANGUAGE_ENGLISH; return true;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE: *static_cast<bool*>(data)=true; return true;
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE: *static_cast<int*>(data)=3;return true;
        case RETRO_ENVIRONMENT_GET_OVERSCAN:
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: *static_cast<bool*>(data)=false;return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: *static_cast<const char**>(data)=dir.c_str();return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            format=*static_cast<retro_pixel_format*>(data);
            return format==RETRO_PIXEL_FORMAT_RGB565 || format==RETRO_PIXEL_FORMAT_XRGB8888 || format==RETRO_PIXEL_FORMAT_0RGB1555;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            for(auto v=static_cast<retro_variable*>(data);v&&v->key;v++){
                const char *p=v->value?strchr(v->value,';'):nullptr;
                if(!p)continue;
                do {++p;} while(*p==' ');
                options[v->key]=std::string(p,strcspn(p,"|"));
            }
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:{
            auto v=static_cast<retro_variable*>(data);
            auto it=options.find(v->key);
            if(pal && !strcmp(v->key,"fceumm_region"))v->value="PAL";
            else if(point && !strcmp(v->key,"fceumm_zapper_mode"))v->value="touchscreen";
            else if(!strcmp(v->key,"gpsp_bios"))v->value="builtin";
            else if(!strcmp(v->key,"gpsp_rtc_time_source"))v->value="system";
            else v->value=it==options.end()?nullptr:it->second.c_str();
            return v->value!=nullptr;
        }
        default:return false;
    }
}
void paint(const void *src,unsigned w,unsigned h,size_t pitch){
    if(!src)return;
    if(!w || !h || w>W || h>H || !pixels || pitch<w*(format==RETRO_PIXEL_FORMAT_XRGB8888?4:2)){
        valid=false;return;
    }
    width=w;height=h;
    for(unsigned y=0;y<h;y++){
        auto in=static_cast<const uint8_t*>(src)+pitch*y;
        auto out=pixels+w*y;
        if(format==RETRO_PIXEL_FORMAT_RGB565) memcpy(out,in,w*2);
        else if(format==RETRO_PIXEL_FORMAT_XRGB8888){
            for(unsigned x=0;x<w;x++){
                uint32_t v=reinterpret_cast<const uint32_t*>(in)[x];
                out[x]=((v>>8)&0xf800)|((v>>5)&0x7e0)|((v>>3)&31);
            }
        }else{
            for(unsigned x=0;x<w;x++){
                uint16_t v=reinterpret_cast<const uint16_t*>(in)[x];
                out[x]=((v&0x7fe0)<<1)|(v&31)|((v>>4)&32);
            }
        }
    }
}
size_t samples(const int16_t *p,size_t frames){
    if(frames && p){
        if(frames>(8192-count)/2){valid=false;return 0;}
        memcpy(audio+count,p,frames*4);
        count+=frames*2;
    }
    return frames;
}
int16_t input(unsigned port,unsigned device,unsigned,unsigned id){
    if(point && device==RETRO_DEVICE_POINTER){
        if(id==RETRO_DEVICE_ID_POINTER_X)return px;
        if(id==RETRO_DEVICE_ID_POINTER_Y)return py;
        return (id==RETRO_DEVICE_ID_POINTER_PRESSED || id==RETRO_DEVICE_ID_POINTER_COUNT) && touching;
    }
    if(port || device!=RETRO_DEVICE_JOYPAD)return 0;
    return id==RETRO_DEVICE_ID_JOYPAD_MASK?pad:(id<16 && (pad&(1u<<id)));
}
size_t ramSize(){
    size_t n=0;
    for(unsigned type:{RETRO_MEMORY_SAVE_RAM,RETRO_MEMORY_RTC}){
        auto p=retro_get_memory_data(type);
        auto len=retro_get_memory_size(type);
        if(p && len<=1024*1024)n+=len;
    }
    return n;
}
void ram(uint8_t *p,bool load){
    for(unsigned type:{RETRO_MEMORY_SAVE_RAM,RETRO_MEMORY_RTC}){
        auto addr=retro_get_memory_data(type);
        auto len=retro_get_memory_size(type);
        if(!len || !addr || len>1024*1024)continue;
        if(load)memcpy(addr,p,len);else memcpy(p,addr,len);
        p+=len;
    }
}
void closeGame(){
    retro_unload_game();retro_deinit();
    pixels=nullptr;
    options.clear();
    std::vector<uint8_t>().swap(rom);
}
}
#define API(t,f) extern "C" JNIEXPORT t JNICALL Java_com_ksu_cartridge_##f
API(jlong,Console_boot)(JNIEnv *env,jclass,jstring path,jobject screen,jboolean european,jboolean pointer){
    if(env->GetDirectBufferCapacity(screen)!=W*H*2)return 0;
    pixels=static_cast<uint16_t*>(env->GetDirectBufferAddress(screen));
    if(!pixels)return 0;
    const char *name=env->GetStringUTFChars(path,nullptr);
    if(!name)return 0;
    file=name;env->ReleaseStringUTFChars(path,name);dir=file.substr(0,file.rfind('/'));
    pal=european;point=pointer;format=RETRO_PIXEL_FORMAT_0RGB1555;
    pad=width=height=count=px=py=0;touching=false;
    retro_set_environment(environment);retro_set_video_refresh(paint);
    retro_set_audio_sample_batch(samples);
    retro_set_audio_sample([](int16_t l,int16_t r){int16_t s[]={l,r};samples(s,1);});
    retro_set_input_poll([](){});retro_set_input_state(input);
    retro_init();
    retro_system_info info{};retro_get_system_info(&info);
    if(!info.need_fullpath){
        FILE *in=fopen(file.c_str(),"rb");
        if(!in){retro_deinit();return 0;}
        fseek(in,0,SEEK_END);long size=ftell(in);rewind(in);
        if(size<1 || size>32*1024*1024){fclose(in);retro_deinit();return 0;}
        rom.resize(size);
        size_t got=fread(rom.data(),1,size,in);fclose(in);
        if(got!=rom.size()){retro_deinit();return 0;}
    }
    retro_game_info game={file.c_str(),rom.empty()?nullptr:rom.data(),rom.size(),nullptr};
    if(!retro_load_game(&game)){retro_deinit();return 0;}
    if(point)retro_set_controller_port_device(1,RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_MOUSE,0));
    retro_system_av_info av{};retro_get_system_av_info(&av);
    if(!(av.timing.fps>=45 && av.timing.fps<=65 && av.timing.sample_rate>=8000 && av.timing.sample_rate<=96000)){
        closeGame();return 0;
    }
    return (static_cast<jlong>(av.timing.sample_rate+0.5)<<32)|static_cast<jlong>(1e9/av.timing.fps+0.5);
}
API(jlong,Console_frame)(JNIEnv *env,jclass,jint keys,jshortArray pcm,jint x,jint y,jboolean pressed){
    px=x;py=y;touching=pressed;pad=keys;count=0;valid=true;
    retro_run();
    if(!valid || count>static_cast<unsigned>(env->GetArrayLength(pcm)))return -1;
    if(count)env->SetShortArrayRegion(pcm,0,count,audio);
    return (static_cast<jlong>(width)<<32)|(height<<16)|count;
}
API(jint,Console_ramBytes)(JNIEnv*,jclass){return ramSize();}
API(jbyteArray,Core_snapshot)(JNIEnv *env,jclass,jboolean battery){
    // Some engines omit the cartridge RAM in a machine state. Keep an explicit copy.
    size_t raw=battery?0:retro_serialize_size(), n=ramSize();
    if((!battery && !raw) || !(raw+n) || raw>4*1024*1024 || raw+n>4*1024*1024)return nullptr;
    std::vector<uint8_t> bytes(raw+n);
    if(raw && !retro_serialize(bytes.data(),raw))return nullptr;
    if(n)ram(bytes.data()+raw,false);
    auto a=env->NewByteArray(bytes.size());
    if(a)env->SetByteArrayRegion(a,0,bytes.size(),reinterpret_cast<jbyte*>(bytes.data()));
    return a;
}
API(jboolean,Core_restore)(JNIEnv *env,jclass,jbyteArray bytes,jboolean battery){
    size_t raw=battery?0:retro_serialize_size(), n=ramSize();
    if((!battery && !raw) || !(raw+n) || raw>4*1024*1024 || raw+n!=static_cast<size_t>(env->GetArrayLength(bytes)))return false;
    auto data=env->GetByteArrayElements(bytes,nullptr);
    if(!data)return false;
    bool ok=!raw || retro_unserialize(data,raw);
    if(ok && n && ramSize()==n)ram(reinterpret_cast<uint8_t*>(data)+raw,true);
    env->ReleaseByteArrayElements(bytes,data,JNI_ABORT);
    return ok;
}
API(void,Core_reset)(JNIEnv*,jclass){retro_reset();}
API(void,Core_close)(JNIEnv*,jclass){closeGame();}
