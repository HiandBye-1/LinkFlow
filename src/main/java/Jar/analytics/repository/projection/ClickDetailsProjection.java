package Jar.analytics.repository.projection;
import java.time.Instant;
public interface ClickDetailsProjection {
    Instant getClickedAt();
    String getReferrer();
    String getUserAgent();
}
