package dev.openfeature.core.multiprovider;

import dev.openfeature.api.ErrorCode;
import dev.openfeature.api.ImmutableMetadata;
import dev.openfeature.api.ProviderEvaluation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString
@EqualsAndHashCode
final class DefaultMultiProviderEvaluation<T> implements MultiProviderEvaluation<T> {
    private final ProviderEvaluation<T> evaluation;
    private final List<ProviderError> providerErrors;

    DefaultMultiProviderEvaluation(ProviderEvaluation<T> evaluation, List<ProviderError> providerErrors) {
        this.evaluation = evaluation;
        this.providerErrors = Collections.unmodifiableList(new ArrayList<>(providerErrors));
    }

    @Override
    public T value() {
        return evaluation.value();
    }

    @Override
    public String variant() {
        return evaluation.variant();
    }

    @Override
    public String reason() {
        return evaluation.reason();
    }

    @Override
    public ErrorCode errorCode() {
        return evaluation.errorCode();
    }

    @Override
    public String errorMessage() {
        return evaluation.errorMessage();
    }

    @Override
    public ImmutableMetadata flagMetadata() {
        return evaluation.flagMetadata();
    }

    @Override
    public List<ProviderError> providerErrors() {
        return providerErrors;
    }
}
