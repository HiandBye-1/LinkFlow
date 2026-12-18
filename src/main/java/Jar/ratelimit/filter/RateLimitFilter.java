package Jar.ratelimit.filter;

import java.io.IOException;
import java.util.Optional;

import org.springframework.web.filter.OncePerRequestFilter;

import Jar.ratelimit.policy.RateLimitType;
import Jar.ratelimit.service.RateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService service;
    private final JsonMapper mapper;

    public RateLimitFilter(RateLimitService service, JsonMapper mapper){
        this.service = service;
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        //ex: POST /user/login

        //path = /user/login
        String path = request.getServletPath();
        //method = POST
        String method = request.getMethod();


        filterChain.doFilter(request, response);
    }

    private Optional<RateLimitType> resolveType(HttpServletRequest request){
        String path = request.getServletPath();
        String method = request.getMethod();

        
        return null;
    }


}
