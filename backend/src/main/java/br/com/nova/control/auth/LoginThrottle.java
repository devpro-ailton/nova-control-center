package br.com.nova.control.auth;
import java.util.*;
final class LoginThrottle {
    private static final long WINDOW=300;
    private long start=Long.MIN_VALUE;
    private int total=0;
    private final Map<String,Integer> users=new HashMap<>();
    synchronized boolean allow(String key,long now){
        if(start==Long.MIN_VALUE||now<start||now-start>=WINDOW){start=now;total=0;users.clear();}
        if(total>=40||users.getOrDefault(key,0)>=8)return false;
        total++;users.merge(key,1,Integer::sum);return true;
    }
    synchronized void success(String key){users.remove(key);}
}
