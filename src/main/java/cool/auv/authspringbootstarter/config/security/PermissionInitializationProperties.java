package cool.auv.authspringbootstarter.config.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 权限清单初始化策略。
 */
@ConfigurationProperties(prefix = "app.security.permission-initialization")
public class PermissionInitializationProperties {

    /**
     * 兼容旧配置；false 等价于 mode=disabled。
     */
    private boolean enabled = true;

    /**
     * sync：幂等同步；validate：只校验缺失项；disabled：不处理。
     */
    private Mode mode = Mode.SYNC;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public Mode effectiveMode() {
        return enabled ? mode : Mode.DISABLED;
    }

    public enum Mode {
        SYNC,
        VALIDATE,
        DISABLED
    }
}
