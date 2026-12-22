package com.maymi.keyboard

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import dev.ffmpegkit.whisper.WhisperModel
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Fully local speech recognition; model is verified before activation. */
object MayMiOfflineVoice {
    interface Listener {
        fun onStatus(message: String)
        fun onCandidates(values: List<String>)
        fun onError(message: String)
    }
    private const val RATE=16000
    private const val MODEL="my-whisper-small-q8.bin"
    private const val URL_MODEL="https://huggingface.co/AladdinChen/trans-local-speech-models/resolve/main/models/my-small-q8-v1/my-whisper-small-q8.bin"
    private const val SHA="0a740e12761acceb1a18b0c2de583511994bc27bbcef9e97a84f20886716d488"
    private const val SIZE=264464624L
    private val executor=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val busy=AtomicBoolean(false)
    private val stopFlag=AtomicBoolean(false)
    @Volatile private var recorder:AudioRecord?=null
    @Volatile private var model:WhisperModel?=null

    @JvmStatic fun start(context:Context,language:String,listener:Listener) {
        if(!busy.compareAndSet(false,true)){post{listener.onError("အသံအင်ဂျင် အလုပ်လုပ်နေပါတယ်။")};return}
        stopFlag.set(false)
        executor.execute {
            try {
                val file=File(context.filesDir,"voice-models/"+MODEL)
                if(!file.exists() || file.length()!=SIZE || digest(file)!=SHA) {
                    file.parentFile?.mkdirs()
                    val part=File(file.parentFile,MODEL+".part")
                    post{listener.onStatus("မြန်မာအသံမော်ဒယ် ၂၆၅ MB ခန့် ဒေါင်းလုဒ်လုပ်နေပါတယ်…")}
                    download(part,listener)
                    if(stopFlag.get()) return@execute
                    if(part.length()!=SIZE || digest(part)!=SHA) throw Exception("မော်ဒယ်ဖိုင် စစ်ဆေးမှု မအောင်မြင်ပါ။")
                    if(file.exists()) file.delete()
                    if(!part.renameTo(file)) throw Exception("မော်ဒယ်ဖိုင် သိမ်းမရပါ။")
                }
                if(stopFlag.get()) return@execute
                if(model==null) {
                    post{listener.onStatus("စက်တွင်းအသံအင်ဂျင် ဖွင့်နေပါတယ်…")}
                    model=runBlocking { Whisper.loadModel(context,file.absolutePath) }
                }
                if(stopFlag.get()) return@execute
                post{listener.onStatus("စကားပြောပါ...")}
                if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                    throw SecurityException("မိုက်ခရိုဖုန်းအသုံးပြုခွင့် မရသေးပါ။")
                val min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
                if(min<=0) throw Exception("မိုက်ခရိုဖုန်း စတင်မရပါ။")
                val rec=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min,8192))
                recorder=rec
                if(rec.state!=AudioRecord.STATE_INITIALIZED) throw Exception("မိုက်ခရိုဖုန်း အသင့်မဖြစ်ပါ။")
                rec.startRecording()
                val pcm=File(context.cacheDir,"maymi-voice.wav")
                FileOutputStream(pcm).use { out ->
                    val buffer=ByteArray(8192)
                    var total=0
                    var speechStarted=false
                    var silenceMs=0L
                    while(!stopFlag.get() && total<RATE*2*20) {
                        val n=rec.read(buffer,0,buffer.size)
                        if(n>0){
                            out.write(buffer,0,n)
                            total+=n
                            var sumSquares=0.0
                            val samples=n/2
                            var p=0
                            while(p+1<n){
                                val sample=((buffer[p].toInt() and 0xff) or (buffer[p+1].toInt() shl 8)).toShort().toInt()
                                sumSquares+=sample.toDouble()*sample.toDouble()
                                p+=2
                            }
                            val rms=if(samples>0) kotlin.math.sqrt(sumSquares/samples) else 0.0
                            val chunkMs=(samples*1000L)/RATE
                            if(rms>=550.0){
                                speechStarted=true
                                silenceMs=0L
                            } else if(speechStarted) {
                                silenceMs+=chunkMs
                            }
                            if(speechStarted && silenceMs>=1500L) break
                        }
                    }
                    if(total<16000 || !speechStarted) throw Exception("အသံမကြားရပါ၊ ထပ်မံပြောဆိုပါ")
                    out.fd.sync()
                    writeHeader(pcm,total)
                }
                try{rec.stop()}catch(_:Exception){}
                recorder=null
                if(stopFlag.get() && pcm.length()<=44){pcm.delete();return@execute}
                post{listener.onStatus("အသံကို စာသားပြောင်းနေပါတယ်…")}
                val result=runBlocking { Whisper.transcribe(model!!,pcm.absolutePath,WhisperConfig(language=language)) }
                pcm.delete()
                val text=result.text.trim()
                if(text.isEmpty()) throw Exception("စကားသံကို စာသားမပြောင်းနိုင်ပါ။")
                post{listener.onCandidates(listOf(text))}
            } catch(e:Exception) {
                post{listener.onError(e.message ?: "အသံမှတ်သားမှု မအောင်မြင်ပါ။")}
            } finally {
                try{recorder?.stop()}catch(_:Exception){}
                try{recorder?.release()}catch(_:Exception){}
                recorder=null
                busy.set(false);stopFlag.set(false)
            }
        }
    }
    @JvmStatic fun stop(){stopFlag.set(true);try{recorder?.stop()}catch(_:Exception){}}
    private fun download(file:File,listener:Listener) {
        val c=URL(URL_MODEL).openConnection() as HttpURLConnection
        c.connectTimeout=20000;c.readTimeout=45000;c.connect()
        try {
            if(c.responseCode !in 200..299) throw Exception("အသံမော်ဒယ် ဒေါင်းလုဒ်မရပါ။")
            c.inputStream.use { input -> FileOutputStream(file).use { output ->
                val b=ByteArray(65536);var count=0L
                while(true){if(stopFlag.get()) throw Exception("ဒေါင်းလုဒ် ရပ်လိုက်ပါပြီ။");val n=input.read(b);if(n<0)break;output.write(b,0,n);count+=n
                    if(count%(8L*1024*1024)<b.size){val p=(count*100/SIZE).toInt();post{listener.onStatus("အသံမော်ဒယ် ဒေါင်းလုဒ်လုပ်နေပါတယ်… "+p+"%")}}
                };output.fd.sync()
            }}
        } finally {c.disconnect()}
    }
    private fun digest(f:File):String {
        val d=MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i->val b=ByteArray(65536);while(true){val n=i.read(b);if(n<0)break;d.update(b,0,n)}}
        return d.digest().joinToString(""){"%02x".format(it)}
    }
    private fun writeHeader(f:File,size:Int) {
        val raf=java.io.RandomAccessFile(f,"rw")
        fun i(v:Int){raf.write(v);raf.write(v shr 8);raf.write(v shr 16);raf.write(v shr 24)}
        fun s(v:Int){raf.write(v);raf.write(v shr 8)}
        raf.seek(0);raf.writeBytes("RIFF");i(36+size);raf.writeBytes("WAVE");raf.writeBytes("fmt ");i(16);s(1);s(1);i(RATE);i(RATE*2);s(2);s(16);raf.writeBytes("data");i(size);raf.close()
    }
    private fun post(action:()->Unit){main.post(action)}
}
