package ecommerce.system.support;

/**
 * 后台密码工具：开发期明文存储，不做任何加密。
 * <p>
 * 保留统一入口，避免各处散落比较逻辑；后续若要加密只需改这里。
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
