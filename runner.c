#include <dlfcn.h>
#include <jni.h>
#include <malloc.h>
#include <stdio.h>
#include <sys/prctl.h>
#include <signal.h>
#include <unistd.h>

int main(int argc, char **argv) {
    prctl(PR_SET_PDEATHSIG, SIGKILL);
    if (getppid()==1 || argc < 2 || argc>64) return 1;
    mallopt(M_BIONIC_SET_HEAP_TAGGING_LEVEL,M_HEAP_TAGGING_LEVEL_NONE);
    void *jvm=dlopen("libjvm.so",RTLD_NOW|RTLD_GLOBAL);
    if(!jvm){fprintf(stderr,"%s\n",dlerror());return 2;}
    jint (*create)(JavaVM**,void**,void*)=dlsym(jvm,"JNI_CreateJavaVM");
    if(!create)return 3;
    JavaVMOption options[64]={0};
    for(int i=1;i<argc;i++)options[i-1].optionString=argv[i];
    JavaVMInitArgs args={JNI_VERSION_1_6,argc-1,options,JNI_FALSE};
    JavaVM *vm;
    JNIEnv *env;
    if(create(&vm,(void**)&env,&args)!=JNI_OK)return 4;
    jclass cls=(*env)->FindClass(env,"Bridge");
    if(cls){
        jmethodID mid=(*env)->GetStaticMethodID(env,cls,"start","()V");
        if(mid)(*env)->CallStaticVoidMethod(env,cls,mid);
    }
    if((*env)->ExceptionCheck(env))(*env)->ExceptionDescribe(env);
    return 5;
}
