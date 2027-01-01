package dev.openfeature.api.exceptions;

@SuppressWarnings("checkstyle:MissingJavadocType")
public abstract class OpenFeatureErrorWithoutStacktrace extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    protected OpenFeatureErrorWithoutStacktrace() {
        super();
    }

    protected OpenFeatureErrorWithoutStacktrace(String message) {
        super(message);
    }

    protected OpenFeatureErrorWithoutStacktrace(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    protected OpenFeatureErrorWithoutStacktrace(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
