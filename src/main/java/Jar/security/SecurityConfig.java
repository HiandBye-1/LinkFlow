package Jar.security;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
//for the @
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.http.HttpMethod;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import Jar.dto.ErrorResponse;
import tools.jackson.databind.json.JsonMapper;


@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public PasswordEncoder encryptedPassword(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilter(HttpSecurity http, 
                                              DaoAuthenticationProvider provider,
                                              SecurityContextRepository securityContextRepository,
                                              JsonMapper jsonMapper) throws Exception {

        http.authorizeHttpRequests(rules -> {rules.requestMatchers(HttpMethod.POST, "/user/register").permitAll(); //for the @post none restricted access
                                             rules.requestMatchers(HttpMethod.GET, "/csrf").permitAll();//csrf code for postman
                                             rules.requestMatchers(HttpMethod.GET, "/r/**").permitAll();
                                             rules.requestMatchers(HttpMethod.POST, "/user/login").permitAll();//for the @post none restricted access
                                             rules.anyRequest().authenticated();
                                            });

        http.securityContext(context -> context.securityContextRepository(securityContextRepository));//use this repo for retrieving and saving
        
        http.logout(logout -> logout.logoutUrl("/logout")
                                    .invalidateHttpSession(true)//invalidate the session
                                    .clearAuthentication(true)//clear the authentication
                                    .logoutSuccessHandler((request, response, authentication)->
                                     response.setStatus(HttpServletResponse.SC_NO_CONTENT))//handling the logout
                    
                    );

        http.exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");

            ErrorResponse errorResponse = new ErrorResponse(HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED", "You are not logged in");

            jsonMapper.writeValue(response.getWriter(), errorResponse);
            
            })
            );
   
        return http.authenticationProvider(provider).build();//build the security chain starting from DAO
    }

    @Bean //comparing password
    public DaoAuthenticationProvider daoAuthenticationProvider(UserDetailService userDetailsService, PasswordEncoder passwordEncoder){
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean //initialize the authentication manager use Dao
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception{
        return authenticationConfiguration.getAuthenticationManager();
    }


    @Bean
    public SecurityContextRepository securityContextRepository(){
        return new HttpSessionSecurityContextRepository();
    }
}
