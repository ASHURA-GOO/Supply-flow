package com.supplyflow.core;

/** Business/validation error. The message is a translation key plus arguments, so it can be shown in any language. */
public class AppException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public final String key;
    public final transient Object[] args;
    public final int status;

    public AppException(String key, Object... args) {
        this(400, key, args);
    }

    public AppException(int status, String key, Object... args) {
        super(key);
        this.key = key;
        this.args = args;
        this.status = status;
    }

    public static AppException forbidden() {
        return new AppException(403, "err.perm");
    }

    public String message(boolean ar) {
        try {
            return String.format(I18n.t(ar, key), args);
        } catch (RuntimeException e) {
            return I18n.t(ar, key);
        }
    }
}
