# Moving to Java SDK 2.0

> Proof of concept. Nothing here is released, and names can still change.

2.0 separates the API from its implementation. Providers and hooks no longer pull in an implementation, and the
implementation can change without breaking them.

| Artifact `dev.openfeature:` | Package `dev.openfeature.` | Content |
|---|---|---|
| `openfeature-api` | `api` | what you compile against: interfaces, immutable data, exceptions |
| `openfeature-sdk` | `core` | the implementation, found at runtime; also the in-memory provider, the multi-provider and the logging hook |
| `sdk` | `sdk` | the 1.x types, as a layer over the two above |

## Two stages

1. **Raise `dev.openfeature:sdk` to 2.0.** Your code stays as it is. 1.x and 2.0 code share one global API and see the
   same providers, hooks and context.
2. **Move to `dev.openfeature.api` when it suits you.** The [recipe](#the-recipe) does most of it.

An application in stage 2 can still use a provider in stage 1: keep `dev.openfeature:sdk` and register that provider
through the 1.x API.

| You write | Stage 1 | Stage 2 |
|---|---|---|
| an application | raise the version | run `MigrateTo2_0`, depend on `openfeature-sdk` |
| a provider | nothing, unless your version range ends before 2.0 | run `MigrateLibraryTo2_0`, depend on `openfeature-api`; emit READY and ERROR if you have [a start-up step](#a-provider-with-a-start-up-step) |
| a hook | as for a provider | the same recipe; decide what `error` does [without an exception](#by-hand) |
| a library that evaluates flags | as for a provider | the same recipe; the application brings the SDK |

If your public methods use OpenFeature types, stage 2 breaks your users. Release it as a major version, and move such
libraries before the ones that depend on them.

## What changed

| | 1.x | 2.0 |
|---|---|---|
| Accessors of evaluations, details, events, options, `HookContext`, `Metadata`, `ClientMetadata` | `getValue()`, `getFlagKey()`, `getName()` | `value()`, `flagKey()`, `name()` |
| Accessors that stay | `Value.asString()`, `EvaluationContext.getTargetingKey()`, `getErrorCode()` on exceptions, `FeatureProvider.getMetadata()`, `ImmutableMetadata.getString(key)` | the same |
| `ProviderEvaluation`, `FlagEvaluationDetails`, `ProviderEventDetails`, `EventDetails` | classes with setters | immutable interfaces with `builder()` and `toBuilder()` |
| Builder types | `ProviderEvaluation.ProviderEvaluationBuilder<T, ?, ?>`, `ImmutableMetadata.ImmutableMetadataBuilder` | `ProviderEvaluation.Builder<T>`, `ImmutableMetadata.Builder` |
| `OpenFeatureAPI` | class | interface. Without an SDK on the class path, evaluations return the default value and setting a provider fails |
| `initialize` | on `FeatureProvider`; the SDK sets the state | on `EventProvider` only; the provider emits its state |
| `FeatureProvider.getState()` | deprecated | gone, see `Client.getProviderState()` |
| `EventProvider` | runs its own threads | hands events to the SDK |
| `Hook.error` | gets an `Exception` | gets `ErrorDetails`, with an `exception()` only if one was thrown |
| `HookContext` | class with `from(..)` and `with..(..)` | interface; `builder()` is for tests |
| `HookData` | `new DefaultHookData()` | `HookData.create()` |
| `Awaitable` | class with `wakeup()` | interface you can only wait for |
| `EvaluationEvent` | `getAttributes()` is a copy you can change | `attributes()` is unmodifiable |
| `ClientMetadata.getName()` | same as `getDomain()` | gone, use `domain()` |
| Constructors of `OpenFeatureError` | public | protected |
| Gone | `OpenFeatureClient`, `LayeredEvaluationContext`, `ExceptionUtils`, `dev.openfeature.sdk.internal` | `Client`, `EvaluationContext.merge`; the rest was internal |

The examples show the changed lines without imports. Tests run the recipe on them and compile the results with
`openfeature-api` alone.

### An application

Getting a client, setting a provider, evaluating and the contexts stay as they are. What you read from details and events
changes, and the providers and hooks that come with the SDK are in `dev.openfeature.core`.

```diff
-        client.onProviderError(event -> System.out.println(event.getProviderName() + ": " + event.getMessage()));
+        client.onProviderError(event -> System.out.println(event.providerName() + ": " + event.message()));
-        System.out.println(details.getFlagKey() + ": " + details.getReason());
-        return details.getValue();
+        System.out.println(details.flagKey() + ": " + details.reason());
+        return details.value();
```

### A provider

Only the imports change, and evaluations that are not made with the builder yet:

```diff
-        ProviderEvaluation<T> evaluation = new ProviderEvaluation<>();
-        evaluation.setValue(parse.apply(table.get(key)));
-        evaluation.setReason(Reason.STATIC.toString());
+        ProviderEvaluation<T> evaluation = ProviderEvaluation.<T>builder()
+                .value(parse.apply(table.get(key)))
+                .reason(Reason.STATIC.toString())
+                .build();
         return evaluation;
```

### A provider with a start-up step

In 1.x a provider was ready when `initialize` returned. In 2.0 it says so itself: READY before the method returns, ERROR
before it throws. Providers without an `initialize` of their own have nothing to do.

- `EventProvider` is a class. If your provider already extends another one, let that one extend `EventProvider`, or keep
  it in a field.
- `super.initialize()` emits READY, so call it last.
- `shutdown` can come while `initialize` still runs: the SDK waits a second and then calls it. Let it end `initialize`.
  Events after it are ignored, and the state stays `NOT_READY`.

> [!WARNING]
> The compiler does not notice if you forget it, the SDK only logs a warning. A provider that emits nothing stays
> `NOT_READY`, and all its flags get their default value.

The recipe adds READY:

```diff
-abstract class RemoteProvider implements FeatureProvider {
+abstract class RemoteProvider extends EventProvider {
+    // OpenFeature 2.0: emit PROVIDER_ERROR before initialize() throws, with the code PROVIDER_FATAL if it can't recover
     @Override
     public void initialize(EvaluationContext ctx) throws Exception {
         connect(ctx);
+        this.emitProviderReady(ProviderEventDetails.builder().build());
     }
```

It can't know which failures are final, so ERROR is yours:

```diff
-    // OpenFeature 2.0: emit PROVIDER_ERROR before initialize() throws, with the code PROVIDER_FATAL if it can't recover
-        connect(ctx);
-        this.emitProviderReady(ProviderEventDetails.builder().build());
+        try {
+            connect(ctx);
+        } catch (Exception e) {
+            emitProviderError(ProviderEventDetails.builder()
+                    .errorCode(ErrorCode.GENERAL)
+                    .message(e.getMessage())
+                    .build());
+            throw e;
+        }
+        emitProviderReady(ProviderEventDetails.builder().build());
```

### A hook

```diff
-        System.out.println(ctx.getFlagKey() + " = " + details.getValue());
+        System.out.println(ctx.flagKey() + " = " + details.value());
-    public void error(HookContext<Object> ctx, Exception error, Map<String, Object> hints) {
-        System.out.println(ctx.getProviderMetadata().getName() + " failed: " + error.getMessage());
+    public void error(HookContext<Object> ctx, ErrorDetails<Object> error, Map<String, Object> hints) {
+        System.out.println(ctx.providerMetadata().name() + " failed: " + error.errorMessage());
```

## The recipe

[OpenRewrite](https://docs.openrewrite.org) recipes in the module `openfeature-rewrite`. Install it with
`./mvnw -P '!deploy' -DskipTests install`, then run this in a project that compiles:

```bash
mvn org.openrewrite.maven:rewrite-maven-plugin:6.46.1:run \
  -Drewrite.recipeArtifactCoordinates=dev.openfeature:openfeature-rewrite:2.0.0-SNAPSHOT \
  -Drewrite.activeRecipes=dev.openfeature.rewrite.MigrateTo2_0
```

| Recipe `dev.openfeature.rewrite.` | Dependency `dev.openfeature:sdk` becomes |
|---|---|
| `MigrateTo2_0` | `openfeature-sdk` |
| `MigrateLibraryTo2_0` | `openfeature-api`; with Maven also `openfeature-sdk` for tests that use `OpenFeatureAPI` or `InMemoryProvider` |
| `MigrateSourcesTo2_0` | stays |

The dependency changes where it is declared. If that is a parent POM, run the recipe there; all its modules change.

### By hand

What has no safe translation stays as it is and gets a comment that starts with `// OpenFeature 2.0:`. Search for it:
most of these don't compile any more, but the first one does.

- `initialize`: ERROR is always by hand. READY is too if the method can end in several places, the class emits events
  already, or it has a base class other than `EventProvider`. So is a call of `super.initialize()`
- setters that don't directly follow the constructor, raw `new ProviderEvaluation()`, `ProviderEvaluation::new`,
  and subclasses of types that are interfaces now
- a use of the exception in `Hook.error` other than `getMessage()`, and calls of `error`, usually in tests of hooks. In a
  raw `Hook`, assign `error.exception()` to an `Optional<Exception>` first
- `Awaitable` as your own latch, internal types such as `TriConsumer`, and the other types that are gone

### What to expect

Tried on copies of three modules of java-sdk-contrib, and the two libraries the flagd provider exposes:

| Module | Sources changed | Compile errors left, main code | Lines by hand, main code / tests |
|---|---|---|---|
| `providers/env-var` | 2 | 0 | 0 / 0 |
| `providers/flagd` | 31 | 11: `TriConsumer`, `Awaitable` as a latch, one setter | 33 / 3 |
| `hooks/open-telemetry` | 6 | 1: recording the exception | 5 / 30 |
| `tools/flagd-api`, `tools/flagd-core` | 6 | 0 | 0 / 0 |

All of them inherit the dependency, so the recipe changed the parent POM of the repository. Only `providers/flagd` got a
change in its own POM, the SDK for tests. Afterwards the main code compiled with `openfeature-api` as its only OpenFeature
artifact, and the unit tests gave the same result as before: 522 run, 2 skipped. Tests with containers were not run.

`initialize` of the flagd provider compiled and was still wrong: it returned early without READY, and 15 tests failed
until it emitted it.

### Known limits

- Run it once. The plugin compiles first, so it fails while comments are open; `runNoFork` skips that.
- Kotlin and Groovy sources were not tried. Gradle was tried on one build file with a literal version only, and the SDK
  for tests is not added there.
- If your class implements `Metadata` and another interface with `getName()`, fix the other one by hand.
- Comments in build files stay. Run your formatter afterwards.
