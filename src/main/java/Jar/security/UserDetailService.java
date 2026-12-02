package Jar.security;
import org.springframework.stereotype.Service;
import Jar.auth.entities.NormalUser;
import Jar.auth.repository.NormalUserRepository;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import Jar.security.dto.CustomUserDetails;
import java.util.List;
import java.util.Collection;

@Service
public class UserDetailService implements UserDetailsService {
    private final NormalUserRepository ur;
    public UserDetailService(NormalUserRepository ur) {
        this.ur = ur;
    }


    //loads user by username
    //then loads user details(username, password, roles) for sping security
    public CustomUserDetails loadUserByUsername(String username){ 
        NormalUser user = ur.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        Collection<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_NORMALUSER"));

        return new CustomUserDetails(user.getId(), user.getUsername(), user.getPassword(), authorities);
    }



}
