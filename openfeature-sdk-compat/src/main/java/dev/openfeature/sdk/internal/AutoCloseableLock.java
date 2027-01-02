package dev.openfeature.sdk.internal;

/**
 * A lock for try-with-resources.
 *
 * @deprecated Part of the 1.x SDK without a successor in 2.0.
 */
@Deprecated
@SuppressWarnings("checkstyle:MissingJavadocType")
public interface AutoCloseableLock extends AutoCloseable {

    /**
     * Override the exception in AutoClosable.
     */
    @Override
    void close();
}
