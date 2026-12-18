package de.frauas.design.backend.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Application-specific security configuration.
 *
 * <p>Properties are prefixed with {@code app.security}.</p>
 */
@Validated
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    /**
     * Whether Swagger UI and the generated OpenAPI documentation are
     * accessible without authentication.
     */
    private boolean swaggerPublic = false;

    public boolean isSwaggerPublic() {
        return this.swaggerPublic;
    }

    public void setSwaggerPublic(boolean swaggerPublic) {
        this.swaggerPublic = swaggerPublic;
    }
}
