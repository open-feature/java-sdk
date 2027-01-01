package dev.openfeature.api.exceptions;

import dev.openfeature.api.ErrorCode;

/**
 * An error was encountered parsing data, such as a flag configuration.
 */
public class ParseError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    public ParseError() {
        super();
    }

    public ParseError(String message) {
        super(message);
    }

    public ParseError(Throwable cause) {
        super(cause == null ? null : cause.getMessage(), cause);
    }

    public ParseError(String message, Throwable cause) {
        super(message, cause);
    }

    @Override
    public ErrorCode getErrorCode() {
        return ErrorCode.PARSE_ERROR;
    }
}
