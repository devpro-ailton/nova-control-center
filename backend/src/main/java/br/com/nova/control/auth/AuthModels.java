package br.com.nova.control.auth;
public final class AuthModels {
    private AuthModels(){}
    public enum Role { ADMIN,OPERATOR,VIEWER }
    public record User(String username,String displayName,Role role,boolean active,boolean mustChange,long createdAt) {}
    record Account(User user,String passwordHash) {}
    public record Identity(User user,String tokenHash) {}
    public record LoginResult(String token,User user,long expiresAt) {}
    public record Audit(long id,long timestamp,String actor,String action,String target,String outcome) {}
}
