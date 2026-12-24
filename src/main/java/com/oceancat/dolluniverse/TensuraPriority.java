package com.oceancat.dolluniverse;

final class TensuraPriority {
    static void comfort(Tensura doll){
        switch(doll.activeVoice){
            case "sad", "tantrum", "hurt", "flee", "wild_cry" -> doll.stopVoice.run();
        }
    }
    static boolean interrupt(String active,String next){
        return !active.equals(next) && priority(next)>priority(active);
    }
    private static int priority(String cue){
        return switch(cue){
            case "death" -> 5;
            case "wild_hit" -> 4;
            case "wild_cry" -> 2;
            case "hurt" -> 2;
            case "flee" -> 1;
            default -> 0;
        };
    }
}
