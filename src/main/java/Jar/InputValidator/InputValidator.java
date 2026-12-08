package Jar.InputValidator;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets; //to count bytes in password instead of string which include images
import java.net.URI;
@Component
public class InputValidator {

    public boolean usernameIsValid(String username) {
        if(username == null || username.length() == 0 || username.length() > 20 || username.length() < 3) return false;
        for(int i = 0; i < username.length(); i++){
            if(Character.isWhitespace(username.charAt(i))) return false;
        }
        return true;
    }

    public boolean passwordIsValid(String password) {
        if(password == null || password.getBytes(StandardCharsets.UTF_8).length > 72 || password.length() < 15) return false;
        for(int i = 0; i < password.length(); i++){
            if(Character.isWhitespace(password.charAt(i))) return false;
        }
        return true;
    }

    public boolean linkIsValid(String link){
        URI uri;
        if (link == null || link.length() == 0 || link.length() > 2048) return false;

        try{
            uri = URI.create(link);
        }catch(IllegalArgumentException e){
            return false;
        }

        if(uri.getHost() == null || !uri.isAbsolute()
                                 || (!uri.getScheme().toLowerCase().equals("https") && !uri.getScheme().toLowerCase().equals("http"))) 
            return false;

        return true;
    }

    public boolean isValidEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        email = email.trim();
        if (email.length() > 254) {
            return false;
        }
        String emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
        return email.matches(emailRegex);
    }

    public boolean isValidPageAndSize(int page, int size) {
        return page >= 0 && size > 0 && size <= 50;
    }


}
