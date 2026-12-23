package br.com.nova.control.history;

public enum Period {
    H1("1h",3600,60), H24("24h",86400,600), D7("7d",604800,3600), D30("30d",2592000,10800);
    private final String key;
    private final long seconds, bucket;
    Period(String key,long seconds,long bucket){this.key=key;this.seconds=seconds;this.bucket=bucket;}
    public String key(){return key;}
    public long seconds(){return seconds;}
    public long bucket(){return bucket;}
    public static Period parse(String key){
        for(var p:values()) if(p.key.equals(key))return p;
        throw new IllegalArgumentException("Período inválido: use 1h, 24h, 7d ou 30d.");
    }
}
