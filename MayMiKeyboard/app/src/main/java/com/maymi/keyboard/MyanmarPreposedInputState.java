package com.maymi.keyboard;

/** Holds preposed Myanmar signs until the next base consonant is entered. */
final class MyanmarPreposedInputState {
    private boolean hasPendingThawetho;
    private boolean hasPendingYayit;

    void pressThawetho(){ hasPendingThawetho=true; }
    void pressYayit(){ hasPendingYayit=true; }
    boolean hasPending(){ return hasPendingThawetho||hasPendingYayit; }
    String preview(){
        return (hasPendingYayit?"\u103C":"")+(hasPendingThawetho?"\u1031":"");
    }
    String consumeForBase(String value){
        if(!isBase(value))return value;
        String result=value+preview();
        cancel();
        return result;
    }
    void cancel(){ hasPendingThawetho=false;hasPendingYayit=false; }
    static boolean isBase(String value){
        if(value==null||value.codePointCount(0,value.length())!=1)return false;
        int cp=value.codePointAt(0);
        return cp>=0x1000&&cp<=0x1021;
    }
}
