package br.com.nova.control;
import java.util.List;

public record Overview(String sourceState, String message, Long ageSeconds, String health,
                       Snapshot metrics, Summary summary, List<Signal> signals) {
    public record Summary(int tracked, int running, int healthy, int attention) {}
    public record Signal(String level, String code, String message) {}
    public static Overview unavailable(String state, String message) {
        return new Overview(state,message,null,"UNKNOWN",null,null,List.of());
    }
}
