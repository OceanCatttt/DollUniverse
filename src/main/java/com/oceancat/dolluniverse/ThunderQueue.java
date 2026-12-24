package com.oceancat.dolluniverse;

import java.util.ArrayDeque;
import java.util.function.Predicate;

final class ThunderQueue<T> {
    private final ArrayDeque<T> waiting=new ArrayDeque<>();
    private long next=Long.MIN_VALUE;
    void add(T sound){waiting.addLast(sound);}
    void clear(){waiting.clear(); next=Long.MIN_VALUE;}
    T poll(long now, Predicate<T> valid){
        if(now<next)return null;
        while(!waiting.isEmpty()){
            T sound=waiting.removeFirst();
            if(valid.test(sound)){
                next=now+2;
                return sound;
            }
        }
        return null;
    }
}
