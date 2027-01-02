import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;

class Checkout {
    private final Client client = OpenFeatureAPI.getInstance().getClient("checkout");

    Checkout() {
        client.onProviderError(event -> System.out.println(event.getProviderName() + ": " + event.getMessage()));
    }

    boolean isExpress(String user) {
        FlagEvaluationDetails<Boolean> details =
                client.getBooleanDetails("express", false, new MutableContext(user));
        System.out.println(details.getFlagKey() + ": " + details.getReason());
        return details.getValue();
    }
}
