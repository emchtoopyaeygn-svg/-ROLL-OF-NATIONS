package com.maymi.keyboard;

import android.content.Context;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxTensorLike;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

import com.sentencepiece.Model;
import com.sentencepiece.Piece;
import com.sentencepiece.Scoring;
import com.sentencepiece.SentencePieceAlgorithm;

import org.json.JSONObject;

import sentencepiece.SentencepieceModel;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Offline English <-> Burmese neural translation using verified INT8 ONNX assets. */
public final class MyTranslationOfflineEngine {
    private static final Object LOCK = new Object();
    private static final int[] BLOCKED_IDS = {0,1,3,4,5,6,7,8,9,10};
    private static final int EOS_ID = 2;
    private static final int BOS_ID = 1;
    private static final int TOKEN_2MY = 4;
    private static final int TOKEN_2EN = 5;
    private static final int TOKEN_FORMAL = 6;
    private static final int TOKEN_SPOKEN = 7;
    private static final int MAX_SOURCE_TOKENS = 1014;
    private static final int MAX_NEW_TOKENS = 128;
    private static final float REPETITION_PENALTY = 1.12f;

    private static OrtEnvironment environment;
    private static OrtSession encoderSession;
    private static OrtSession decoderSession;
    private static Model sentencePieceModel;
    private static SentencePieceAlgorithm sentencePieceAlgorithm;
    private static File modelDirectory;

    private MyTranslationOfflineEngine() {}

    public static String translate(Context context, String source,
                                   boolean myanmarToEnglish, boolean spokenStyle) throws Exception {
        if(source==null || source.trim().isEmpty())return "";
        synchronized(LOCK){
            ensureLoaded(context.getApplicationContext());
            List<Integer> pieces=sentencePieceModel.encodeNormalized(source.trim(),sentencePieceAlgorithm);
            if(pieces.isEmpty())throw new IllegalArgumentException("ဘာသာပြန်မယ့်စာကို Token မခွဲနိုင်ပါ။");
            List<Long> sourceIds=new ArrayList<>();
            sourceIds.add(myanmarToEnglish?TOKEN_2EN:TOKEN_2MY);
            sourceIds.add(spokenStyle?TOKEN_SPOKEN:TOKEN_FORMAL);
            int count=Math.min(MAX_SOURCE_TOKENS,pieces.size());
            for(int i=0;i<count;i++)sourceIds.add(pieces.get(i).longValue());
            sourceIds.add((long)EOS_ID);
            long[] sourceArray=new long[sourceIds.size()];
            for(int i=0;i<sourceIds.size();i++)sourceArray[i]=sourceIds.get(i);

            List<Long> generated=new ArrayList<>();
            generated.add((long)BOS_ID);
            Set<Long> seen=new HashSet<>();
            try(OnnxTensor sourceTensor=OnnxTensor.createTensor(environment,new long[][]{sourceArray});
                OrtSession.Result encoderResult=encoderSession.run(
                        Collections.singletonMap("input_ids",sourceTensor))){
                Map<String,OnnxTensorLike> decoderInputs=new HashMap<>();
                String[] names={"cross_k0","cross_v0","cross_k1","cross_v1",
                        "cross_k2","cross_v2","enc_mask"};
                for(String name:names){
                    OnnxValue value=encoderResult.get(name).orElseThrow(
                            ()->new IllegalStateException("Encoder output missing: "+name));
                    if(!(value instanceof OnnxTensor))
                        throw new IllegalStateException("Invalid encoder output: "+name);
                    decoderInputs.put(name,(OnnxTensor)value);
                }
                for(int step=0;step<MAX_NEW_TOKENS;step++){
                    long[] targetArray=new long[generated.size()];
                    for(int i=0;i<generated.size();i++)targetArray[i]=generated.get(i);
                    try(OnnxTensor targetTensor=OnnxTensor.createTensor(
                            environment,new long[][]{targetArray})){
                        decoderInputs.put("decoder_input_ids",targetTensor);
                        try(OrtSession.Result decoderResult=decoderSession.run(decoderInputs)){
                            OnnxValue value=decoderResult.get("logits").orElseThrow(
                                    ()->new IllegalStateException("Decoder logits missing"));
                            if(!(value instanceof OnnxTensor))
                                throw new IllegalStateException("Invalid decoder logits");
                            FloatBuffer logits=((OnnxTensor)value).getFloatBuffer();
                            if(logits==null||logits.capacity()<65536)
                                throw new IllegalStateException("Decoder returned an invalid vocabulary tensor");
                            long bestId=0;
                            float bestScore=Float.NEGATIVE_INFINITY;
                            for(int token=0;token<65536;token++){
                                boolean blocked=false;
                                for(int blockedId:BLOCKED_IDS)if(token==blockedId){blocked=true;break;}
                                if(blocked)continue;
                                float score=logits.get(token);
                                if(seen.contains((long)token))
                                    score=score>0?score/REPETITION_PENALTY:score*REPETITION_PENALTY;
                                if(score>bestScore){bestScore=score;bestId=token;}
                            }
                            if(bestId==EOS_ID)break;
                            generated.add(bestId);
                            seen.add(bestId);
                        }
                    }
                }
            }
            List<Integer> outputIds=new ArrayList<>();
            for(int i=1;i<generated.size();i++){
                long id=generated.get(i);
                if(id>=11&&id<=Integer.MAX_VALUE)outputIds.add((int)id);
            }
            String result=sentencePieceModel.decodeSmart(outputIds).trim();
            if(result.isEmpty())throw new IllegalStateException("Offline model returned an empty translation");
            return result;
        }
    }

    private static void ensureLoaded(Context context) throws Exception {
        if(encoderSession!=null&&decoderSession!=null&&sentencePieceModel!=null)return;
        JSONObject manifest;
        try(InputStream input=context.getAssets().open("translation/manifest.json");
            BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            StringBuilder json=new StringBuilder();String line;
            while((line=reader.readLine())!=null)json.append(line);
            manifest=new JSONObject(json.toString());
        }
        modelDirectory=new File(context.getFilesDir(),"maymi-translation/"+manifest.optString("revision","model"));
        if(!modelDirectory.exists()&&!modelDirectory.mkdirs())
            throw new IllegalStateException("Offline model folder ဖန်တီးမရပါ။");
        File encoderFile=copyVerifiedAsset(context,"translation/translation_encoder_int8.onnx",
                "translation_encoder_int8.onnx",manifest.getString("encoder_sha256"));
        File decoderFile=copyVerifiedAsset(context,"translation/translation_decoder_int8.onnx",
                "translation_decoder_int8.onnx",manifest.getString("decoder_sha256"));
        File tokenizerFile=copyVerifiedAsset(context,"translation/tokenizer.model",
                "tokenizer.model",manifest.getString("tokenizer_sha256"));

        SentencepieceModel.ModelProto proto;
        try(InputStream tokenizerInput=new FileInputStream(tokenizerFile)){
            proto=SentencepieceModel.ModelProto.parseFrom(tokenizerInput);
        }
        Model parsed=new Model();
        int id=0;
        for(SentencepieceModel.ModelProto.SentencePiece piece:proto.getPiecesList()){
            parsed.addPiece(piece.getPiece(),id++,piece.getScore(),Piece.mapType(piece.getType()));
        }
        if(id!=65536)throw new IllegalStateException("SentencePiece vocabulary size mismatch: "+id);

        OrtEnvironment env=OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options=new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(Math.max(1,Math.min(4,Runtime.getRuntime().availableProcessors()-1)));
        options.setInterOpNumThreads(1);
        OrtSession newEncoder=null;
        OrtSession newDecoder=null;
        try{
            newEncoder=env.createSession(encoderFile.getAbsolutePath(),options);
            newDecoder=env.createSession(decoderFile.getAbsolutePath(),options);
        }catch(Exception error){
            if(newEncoder!=null)newEncoder.close();
            if(newDecoder!=null)newDecoder.close();
            throw error;
        }finally{
            options.close();
        }
        environment=env;
        encoderSession=newEncoder;
        decoderSession=newDecoder;
        sentencePieceModel=parsed;
        sentencePieceAlgorithm=new SentencePieceAlgorithm(true,Scoring.HIGHEST_SCORE);
    }

    private static File copyVerifiedAsset(Context context,String assetName,
                                          String fileName,String expectedSha) throws Exception {
        File target=new File(modelDirectory,fileName);
        if(target.isFile()&&expectedSha.equals(sha256(target)))return target;
        File temporary=new File(modelDirectory,fileName+".part");
        if(temporary.exists())temporary.delete();
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream input=context.getAssets().open(assetName);
            FileOutputStream output=new FileOutputStream(temporary)){
            byte[] buffer=new byte[1024*1024];int read;
            while((read=input.read(buffer))!=-1){
                output.write(buffer,0,read);
                digest.update(buffer,0,read);
            }
            output.getFD().sync();
        }catch(Exception error){
            temporary.delete();
            throw error;
        }
        String actual=toHex(digest.digest());
        if(!expectedSha.equals(actual)){
            temporary.delete();
            throw new SecurityException("Offline model checksum မကိုက်ညီပါ: "+fileName);
        }
        if(target.exists()&&!target.delete()){
            temporary.delete();
            throw new IllegalStateException("အဟောင်း Model ဖိုင်ကို အစားထိုးမရပါ။");
        }
        if(!temporary.renameTo(target)){
            temporary.delete();
            throw new IllegalStateException("Offline model ဖိုင် သိမ်းမရပါ။");
        }
        return target;
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream input=new FileInputStream(file)){
            byte[] buffer=new byte[1024*1024];int read;
            while((read=input.read(buffer))!=-1)digest.update(buffer,0,read);
        }
        return toHex(digest.digest());
    }

    private static String toHex(byte[] bytes){
        StringBuilder value=new StringBuilder(bytes.length*2);
        for(byte b:bytes)value.append(String.format(java.util.Locale.ROOT,"%02x",b&0xff));
        return value.toString();
    }
}
