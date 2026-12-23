package Jar.ratelimit.filter;

import java.io.IOException;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.service.RateLimitService;
import Jar.security.dto.CustomUserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.security.core.Authentication;
import Jar.ratelimit.dto.RateLimitResult;
import Jar.dto.ErrorResponse;


public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService service;
    private final JsonMapper mapper;


    public RateLimitFilter(RateLimitService service, JsonMapper mapper){
        this.service = service;
        this.mapper = mapper;

    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {


        RateLimitType type = resolveType(request);
        //current endpoint is not include in rate limiting
        if(type == null){
            filterChain.doFilter(request, response);
            return;
        }

        
        String key = resolveKey(request, type);
        if(key == null || key.isBlank()){
            writeErrorResponse(response, 401, "UNAUTHENTICATED", "Authentication is required");
            return;
        } 

        //boolean and retryafterseconds
        RateLimitResult result = service.checkRequest(key,type);
        if(!result.allowed()){
            response.setHeader("Retry-After",String.valueOf(result.retryAfterSeconds()));
            writeErrorResponse(response, 429, "TOO_MANY_REQUESTS", "Too many requests, please try again later");
            return;
        }



        //continue the chain to controller for ex if passed
        filterChain.doFilter(request, response);
    }

    //this methods can still be updated based on the enpoints
    private String resolveKey(HttpServletRequest request, RateLimitType type){
        if(type == RateLimitType.LOGIN || 
            type == RateLimitType.REGISTER ||
            type == RateLimitType.REDIRECT ||
            type == RateLimitType.CSRF) return "ip:"+request.getRemoteAddr();
        if(type == RateLimitType.PROFILE || 
            type == RateLimitType.ANALYTICS ||
            type == RateLimitType.URL_SHORTEN ||
            type == RateLimitType.EMAIL_REQUEST||
            type == RateLimitType.OTP_VERIFY){
                Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
                if(authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof CustomUserDetails){
        
                    CustomUserDetails user = (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
                    return "userid:" + user.getUserId();
                }
        }

        return null;
    }


    private RateLimitType resolveType(HttpServletRequest request){
        String path = request.getServletPath();
        String method = request.getMethod();

        boolean isGetOrHead = method.equals("GET") || method.equals("HEAD");
        boolean isPost = method.equals("POST");


        if(isGetOrHead){//GET
            if(path.equals("/user/profile")) return RateLimitType.PROFILE;
            if(path.equals("/csrf")) return RateLimitType.CSRF;

            //for GET /r/something
            if(path.matches("/r/[^/]+")) return RateLimitType.REDIRECT;
            //for GET /url/something/analytics/summary
            //or
            //for GET /url/something/analytics/clicks
            if(path.matches("/url/[^/]+/analytics/(summary|clicks)")) return RateLimitType.ANALYTICS;
        }

        if(isPost){//POST
            if(path.equals("/user/login")) return RateLimitType.LOGIN;
            if(path.equals("/user/register")) return RateLimitType.REGISTER;
            if(path.equals("/url/shorten")) return RateLimitType.URL_SHORTEN;
            if(path.equals("/user/email/verify-request")) return RateLimitType.EMAIL_REQUEST;
            if(path.equals("/user/email/verify")) return RateLimitType.OTP_VERIFY;
        }
        
        return null;
    }

    private void writeErrorResponse(HttpServletResponse response, int status, String error, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        ErrorResponse errorResponse= new ErrorResponse(status, error, message);
        mapper.writeValue(response.getWriter(), errorResponse);
    }


}
