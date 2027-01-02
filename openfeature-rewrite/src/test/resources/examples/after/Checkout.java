import dev.openfeature.api.Client;
import dev.openfeature.api.FlagEvaluationDetails;
import dev.openfeature.api.MutableContext;
import dev.openfeature.api.OpenFeatureAPI;

class Checkout {
    private final Client client = OpenFeatureAPI.getInstance().getClient("checkout");

    Checkout() {
        client.onProviderError(event -> System.out.println(event.providerName() + ": " + event.message()));
    }

    boolean isExpress(String user) {
        FlagEvaluationDetails<Boolean> details =
                client.getBooleanDetails("express", false, new MutableContext(user));
        System.out.println(details.flagKey() + ": " + details.reason());
        return details.value();
    }
}
