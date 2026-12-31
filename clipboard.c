#include <jni.h>
#include <pthread.h>
static JavaVM *vm;
static jclass clipboard;

static void *reply(void *unused){
    JNIEnv *e;
    if((*vm)->AttachCurrentThread(vm,&e,NULL)!=JNI_OK)return NULL;
    jmethodID mid=(*e)->GetStaticMethodID(e,clipboard,"systemClipboardDataReceived","(Ljava/lang/String;Ljava/lang/String;)V");
    if(mid)(*e)->CallStaticVoidMethod(e,clipboard,mid,NULL,NULL);
    (*vm)->DetachCurrentThread(vm);
    return NULL;
}

JNIEXPORT void JNICALL Java_net_java_openjdk_cacio_ctc_CTCClipboard_nQuerySystemClipboard(JNIEnv *e,jclass cls){
    if(!clipboard){
        (*e)->GetJavaVM(e,&vm);
        clipboard=(*e)->NewGlobalRef(e,cls);
    }
    pthread_t thread;
    if(!pthread_create(&thread,NULL,reply,NULL))pthread_detach(thread);
    else (*e)->ThrowNew(e,(*e)->FindClass(e,"java/lang/IllegalStateException"),"Clipboard thread failed");
}
JNIEXPORT void JNICALL Java_net_java_openjdk_cacio_ctc_CTCClipboard_nPutClipboardData(JNIEnv *e,jclass cls,jstring a,jstring b){}
