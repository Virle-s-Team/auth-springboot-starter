package cool.auv.authspringbootstarter.config.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 默认管理员账号初始化配置。
 */
@ConfigurationProperties(prefix = "app.security.bootstrap-admin")
public class AdminBootstrapProperties {

    private boolean enabled = true;

    private String username = "admin";

    private String password = "123456";

    private String realName = "管理员";

    private String roleCode = "ADMIN";

    private String roleName = "超级管理员";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(String roleCode) {
        this.roleCode = roleCode;
    }

    public String getRoleName() {
        return roleName;
    }

    public void setRoleName(String roleName) {
        this.roleName = roleName;
    }
}
