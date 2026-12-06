package ecommerce.user.support;

/**
 * PC 端密码工具：开发期明文存储，不做任何加密。
 * <p>
 * 与后台 admin 的 PasswordUtil 分开：C 端用户密码与管理员密码互不影响。
 */
public final class PasswordUtil {

    private PasswordUtil() {
    }

    /** 明文存储：原样返回 */
    public static String encode(String rawPassword) {
        return rawPassword;
    }

    /** 明文比对 */
    public static boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        return storedPassword.equals(rawPassword);
    }
}
