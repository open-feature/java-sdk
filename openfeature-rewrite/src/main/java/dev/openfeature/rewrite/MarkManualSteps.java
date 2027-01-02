package dev.openfeature.rewrite;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.TypeTree;

/**
 * Puts a comment in front of code that has no direct counterpart in 2.0. The code itself stays as it is, and after the
 * migration the compiler rejects it.
 */
public class MarkManualSteps extends Recipe {

    private static final String SDK = "dev.openfeature.sdk.";
    private static final String INTERNAL = SDK + "internal.";

    private static final String IMMUTABLE = "this type is immutable, build a new instance with builder()";
    private static final String COPY = "this type is immutable, change a copy with toBuilder()";
    private static final String CONTEXT = "contexts are not changed or copied, tests create them with builder()";
    private static final String AWAITABLE =
            "Awaitable is an interface without wakeup(), use a CountDownLatch or a CompletableFuture";
    private static final String NO_SUBCLASS = "this type is an interface now, don't extend it, use its builder()";

    private static final MethodMatcher GET_STATE = new MethodMatcher(SDK + "FeatureProvider getState()", true);
    private static final String NO_STATE = "getState() is gone, the SDK keeps the state, see Client.getProviderState()";

    /** Calls by pattern. */
    private static final Map<MethodMatcher, String> CALLS = new LinkedHashMap<>();

    /** Classes that became interfaces, so they can't be extended or created any more. */
    private static final Map<String, String> CLASSES = new LinkedHashMap<>();

    /** Types without a successor. */
    private static final Map<String, String> REMOVED = new LinkedHashMap<>();

    static {
        for (String type :
                List.of("ProviderEvaluation", "FlagEvaluationDetails", "ProviderEventDetails", "EventDetails")) {
            CALLS.put(new MethodMatcher(SDK + type + " set*(*)", true), COPY);
            CLASSES.put(SDK + type, NO_SUBCLASS);
        }
        CALLS.put(new MethodMatcher(SDK + "multiprovider.ProviderError set*(*)"), IMMUTABLE);
        CLASSES.put(SDK + "multiprovider.ProviderError", IMMUTABLE);
        CLASSES.put(SDK + "multiprovider.MultiProviderEvaluation", NO_SUBCLASS);
        CLASSES.put(SDK + "Awaitable", AWAITABLE);
        CALLS.put(new MethodMatcher(SDK + "HookContext with*(*)"), CONTEXT);
        CALLS.put(new MethodMatcher(SDK + "HookContext from(..)"), CONTEXT);
        CALLS.put(new MethodMatcher(SDK + "Awaitable wakeup()", true), AWAITABLE);
        CALLS.put(
                new MethodMatcher(SDK + "FlagEvaluationOptions$FlagEvaluationOptionsBuilder clearHooks()"),
                "clearHooks() is gone, start with a new builder()");

        CALLS.put(GET_STATE, NO_STATE);

        REMOVED.put(SDK + "DefaultHookData", "DefaultHookData is not public, use HookData.create()");
        REMOVED.put(SDK + "OpenFeatureClient", "OpenFeatureClient is not public, use Client");
        REMOVED.put(SDK + "LayeredEvaluationContext", "LayeredEvaluationContext is not public, use merge()");
        REMOVED.put(SDK + "exceptions.ExceptionUtils", "ExceptionUtils is not public, write it out");
        for (String type : List.of(
                "TriConsumer",
                "ObjectUtils",
                "ExcludeFromGeneratedCoverageReport",
                "ConfigurableThreadFactory",
                "AutoCloseableLock",
                "AutoCloseableReentrantReadWriteLock")) {
            REMOVED.put(INTERNAL + type, type + " is internal and has no successor, bring your own");
        }
    }

    /** Whether the type has no successor, so that it stays in the code until somebody replaces it. */
    static boolean isRemoved(String type) {
        return REMOVED.containsKey(type);
    }

    @Override
    public String getDisplayName() {
        return "Mark what has to be migrated by hand";
    }

    @Override
    public String getDescription() {
        return "Adds a comment that starts with `OpenFeature 2.0:` and says what to do.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.or(new UsesType<>(SDK + "*", false), new UsesType<>(SDK + "*..*", false)), new Visitor());
    }

    private static final class Visitor extends HintVisitor {

        @Override
        public J visitMethodInvocation(J.MethodInvocation call, ExecutionContext ctx) {
            CALLS.forEach((matcher, hint) -> {
                if (matcher.matches(call)) {
                    hint(hint);
                }
            });
            return super.visitMethodInvocation(call, ctx);
        }

        @Override
        public J visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
            if (method.getMethodType() != null && GET_STATE.matches(method.getMethodType())) {
                hint(NO_STATE);
            }
            return super.visitMethodDeclaration(method, ctx);
        }

        @Override
        public J visitMemberReference(J.MemberReference reference, ExecutionContext ctx) {
            CALLS.forEach((matcher, hint) -> {
                if (matcher.matches(reference)) {
                    hint(hint);
                }
            });
            String hint = CLASSES.get(nameOf(reference.getContaining().getType()));
            if (hint != null && "new".equals(reference.getReference().getSimpleName())) {
                hint(NO_SUBCLASS.equals(hint) ? IMMUTABLE : hint);
            }
            return super.visitMemberReference(reference, ctx);
        }

        @Override
        public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
            TypeTree type = newClass.getClazz();
            String hint = type == null ? null : CLASSES.get(nameOf(type.getType()));
            if (hint != null) {
                hint(NO_SUBCLASS.equals(hint) && newClass.getBody() == null ? IMMUTABLE : hint);
            }
            return super.visitNewClass(newClass, ctx);
        }

        @Override
        public J visitClassDeclaration(J.ClassDeclaration declaration, ExecutionContext ctx) {
            String hint = declaration.getExtends() == null
                    ? null
                    : CLASSES.get(nameOf(declaration.getExtends().getType()));
            if (hint != null) {
                hint(hint);
            }
            return super.visitClassDeclaration(declaration, ctx);
        }

        @Override
        public J visitImport(J.Import anImport, ExecutionContext ctx) {
            return anImport;
        }

        @Override
        public J visitIdentifier(J.Identifier identifier, ExecutionContext ctx) {
            String name = nameOf(identifier.getType());
            String hint = REMOVED.get(name);
            if (hint != null && name.endsWith("." + identifier.getSimpleName())) {
                hintForFile(hint); // once per file is enough
            }
            return super.visitIdentifier(identifier, ctx);
        }
    }
}
