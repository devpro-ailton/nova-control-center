package br.com.nova.control.auth;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
    // O painel usa somente tokens opacos; não cria usuário/senha padrão do Spring.
    @Bean org.springframework.security.core.userdetails.UserDetailsService disabledDefaultUsers(){
        return username->{throw new org.springframework.security.core.userdetails.UsernameNotFoundException("Autenticação local por token.");};
    }
    @Bean
    SecurityFilterChain api(HttpSecurity http,AuthService service)throws Exception{
        http.csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
            .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->res.setStatus(401))
                .accessDeniedHandler((req,res,ex)->res.setStatus(403)))
            .authorizeHttpRequests(a->a
                .requestMatchers(HttpMethod.GET,"/actuator/health").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/v3/auth/login").permitAll()
                .requestMatchers("/api/v3/auth/me","/api/v3/auth/logout","/api/v3/auth/password").authenticated()
                .requestMatchers("/api/v3/accounts","/api/v3/accounts/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET,"/api/v3/nova/overview").hasRole("ADMIN")
                .requestMatchers("/api/v4/operations").hasRole("ADMIN")
                .requestMatchers("/api/v5/governance","/api/v5/governance/**").hasRole("ADMIN")
                .requestMatchers("/api/v3/audit").hasAnyRole("ADMIN","OPERATOR")
                .requestMatchers(HttpMethod.GET,"/api/v1/**","/api/v2/**").hasAnyRole("ADMIN","OPERATOR","VIEWER")
                .anyRequest().denyAll())
            .addFilterBefore(new TokenFilter(service),UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
    static final class TokenFilter extends OncePerRequestFilter {
        private final AuthService service;
        TokenFilter(AuthService service){this.service=service;}
        @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
                throws ServletException,IOException{
            String header=req.getHeader("Authorization");
            if(header!=null&&header.startsWith("Bearer ")){
                try{
                    var identity=service.authenticate(header.substring(7));
                    if(identity!=null){
                        String authority=identity.user().mustChange()?"ROLE_PASSWORD_CHANGE":"ROLE_"+identity.user().role().name();
                        var context=SecurityContextHolder.createEmptyContext();
                        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(identity,null,List.of(new SimpleGrantedAuthority(authority))));
                        SecurityContextHolder.setContext(context);
                    }
                }catch(SQLException e){res.setStatus(503);return;}
            }
            chain.doFilter(req,res);
        }
    }
}
