package dev.openfeature.sdk;

import java.util.List;

/**
 * Interface used to resolve flags of varying types.
 *
 * <p><b>API note:</b> not intended for external implementation. Additive method changes
 * (such as new flag-value-type accessors) are considered non-breaking.
 *
 * @deprecated Use {@link dev.openfeature.api.Client}.
 */
@Deprecated
public interface Client extends Features, Tracking, EventBus<Client> {
    ClientMetadata getMetadata();

    /**
     * Return an optional client-level evaluation context.
     *
     * @return {@link EvaluationContext}
     */
    EvaluationContext getEvaluationContext();

    /**
     * Set the client-level evaluation context.
     *
     * @param ctx Client level context.
     */
    Client setEvaluationContext(EvaluationContext ctx);

    /**
     * Adds hooks for evaluation.
     * Hooks are run in the order they're added in the before stage. They are run in reverse order for all other stages.
     *
     * @param hooks The hook to add.
     */
    Client addHooks(Hook... hooks);

    /**
     * Fetch the hooks associated to this client.
     *
     * @return A list of {@link Hook}s.
     */
    List<Hook> getHooks();

    /**
     * Returns the current state of the associated provider.
     *
     * @return the provider state
     */
    ProviderState getProviderState();
}
