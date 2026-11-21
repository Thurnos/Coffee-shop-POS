package com.brewpos.security;

import com.brewpos.api.Dtos.ApiError;
import com.brewpos.api.Dtos.LoginResponse;
import com.brewpos.repo.StaffUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * Session-cookie login plus CSRF protection.
 * <ul>
 *   <li>The browser keeps an HttpOnly session cookie, so the live event stream (which cannot send custom headers) works.</li>
 *   <li>Every non-GET call must carry the X-XSRF-TOKEN header (the page reads it from the XSRF-TOKEN cookie).</li>
 *   <li>Roles decide what each person may do; see the matcher list below.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper json, StaffUserRepository staff) throws Exception {
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);   // load the token eagerly so the cookie is always set

        http
            .addFilterAfter(new ActiveUserFilter(staff), SecurityContextHolderFilter.class)
            .csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers("/api/auth/login"))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/index.html", "/favicon.ico", "/error").permitAll()
                .requestMatchers("/api/auth/login").permitAll()
                .requestMatchers("/api/auth/**").authenticated()

                .requestMatchers(HttpMethod.GET, "/api/menu/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/menu/*/availability", "/api/menu/*/stock").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers("/api/menu/**").hasRole("OWNER")

                .requestMatchers(HttpMethod.POST, "/api/orders").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers(HttpMethod.POST, "/api/orders/*/void").hasRole("OWNER")
                .requestMatchers(HttpMethod.POST, "/api/orders/*/print").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers(HttpMethod.GET, "/api/orders/*/receipt").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers("/api/orders/**", "/api/events").authenticated()

                .requestMatchers("/api/customers/**").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers(HttpMethod.GET, "/api/shifts").hasRole("OWNER")
                .requestMatchers("/api/shifts/**").hasAnyRole("OWNER", "CASHIER")
                .requestMatchers("/api/reports/**", "/api/staff/**", "/api/print/**", "/api/settings/**").hasRole("OWNER")
                .anyRequest().denyAll())
            .formLogin(f -> f
                .loginPage("/index.html")                      // stops Spring generating its own login page
                .loginProcessingUrl("/api/auth/login")
                .successHandler((req, res, auth) -> {
                    var u = staff.findByUsername(auth.getName()).orElseThrow();
                    write(res, json, 200, new LoginResponse(u.getUsername(), u.getDisplayName(), u.getRole(),
                            u.isMustChangePassword()));
                })
                .failureHandler((req, res, ex) -> write(res, json, 401, new ApiError(
                        ex instanceof LockedException
                                ? "Too many wrong attempts. Try again in a few minutes."
                                : "Wrong username or password"))))
            .logout(l -> l.logoutUrl("/api/auth/logout")
                          .logoutSuccessHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value())))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                .accessDeniedHandler((req, res, ex) -> write(res, json, 403, new ApiError(
                        ex instanceof CsrfException
                                ? "Your session is out of date. Reload the page and try again."
                                : "Your role is not allowed to do this"))));
        return http.build();
    }

    private static void write(HttpServletResponse res, ObjectMapper json, int status, Object body) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(res.getWriter(), body);
    }
}
