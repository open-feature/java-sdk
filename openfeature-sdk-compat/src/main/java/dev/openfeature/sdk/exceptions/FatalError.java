package dev.openfeature.sdk.exceptions;

import dev.openfeature.sdk.ErrorCode;
import lombok.Getter;
import lombok.experimental.StandardException;

/**
 * The provider can not recover.
 *
 * @deprecated Use {@link dev.openfeature.api.exceptions.FatalError}.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
@StandardException
public class FatalError extends OpenFeatureError {
    private static final long serialVersionUID = 1L;

    @Getter
    private final ErrorCode errorCode = ErrorCode.PROVIDER_FATAL;
}
