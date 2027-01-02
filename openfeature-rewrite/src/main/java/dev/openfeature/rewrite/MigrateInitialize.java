package dev.openfeature.rewrite;

import java.util.ArrayList;
import java.util.List;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.Statement;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.Markers;

/**
 * In 2.0 only an {@code EventProvider} has {@code initialize}, and it reports the outcome itself: READY before the
 * method returns, ERROR before it throws. One that reports nothing compiles, but is never used. The SDK warns about it.
 *
 * <p>A provider that only implements {@code FeatureProvider} extends {@code EventProvider} instead. READY is added at
 * the end of the method if there is only one end and nothing in the class emits events already. ERROR always needs a
 * decision, so there is always a hint.
 */
public class MigrateInitialize extends Recipe {

    private static final String SDK = "dev.openfeature.sdk.";
    private static final String FEATURE_PROVIDER = SDK + "FeatureProvider";
    private static final String EVENT_PROVIDER = SDK + "EventProvider";
    private static final String EVENT_DETAILS = SDK + "ProviderEventDetails";

    private static final MethodMatcher INITIALIZE =
            new MethodMatcher(FEATURE_PROVIDER + " initialize(" + SDK + "EvaluationContext)", true);
    private static final MethodMatcher INITIALIZE_DOMAIN =
            new MethodMatcher(FEATURE_PROVIDER + " initialize(" + SDK + "EvaluationContext, java.lang.String)", true);
    private static final MethodMatcher EMIT = new MethodMatcher(EVENT_PROVIDER + " emit*(..)", true);

    private static final String EMIT_ERROR =
            "emit PROVIDER_ERROR before initialize() throws, with the code PROVIDER_FATAL if it can't recover";
    private static final String EMIT_BOTH =
            "initialize() has to emit PROVIDER_READY before it returns and PROVIDER_ERROR before it throws";
    private static final String EXTEND =
            "only the class EventProvider has initialize(): let the base class extend it, or use the base as a field";
    private static final String SUPER = "super.initialize() emits PROVIDER_READY now, so call it last";
    private static final String CALL = "only an EventProvider has initialize(), check for it";

    private static final String[] STUBS = {
        "package dev.openfeature.sdk; public class ProviderEventDetails {"
                + "public static ProviderEventDetailsBuilder<?, ?> builder() { return null; }"
                + "public abstract static class ProviderEventDetailsBuilder<C extends ProviderEventDetails,"
                + " B extends ProviderEventDetailsBuilder<C, B>> { public abstract C build(); } }",
        "package dev.openfeature.sdk; public class Awaitable {}",
        "package dev.openfeature.sdk; public abstract class EventProvider {"
                + "public Awaitable emitProviderReady(ProviderEventDetails details) { return null; } }"
    };

    @Override
    public String getDisplayName() {
        return "Let providers report the outcome of their initialization";
    }

    @Override
    public String getDescription() {
        return "`initialize` is part of `EventProvider` only, and has to emit READY or ERROR.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(SDK + "*", false), new Visitor());
    }

    private static final class Visitor extends HintVisitor {

        @Override
        public J visitClassDeclaration(J.ClassDeclaration declaration, ExecutionContext ctx) {
            boolean initializes = declaration.getBody().getStatements().stream()
                    .anyMatch(statement ->
                            statement instanceof J.MethodDeclaration && isInitialize((J.MethodDeclaration) statement));
            if (!initializes || TypeUtils.isAssignableTo(EVENT_PROVIDER, declaration.getType())) {
                return super.visitClassDeclaration(declaration, ctx);
            }
            if (!canExtendEventProvider(declaration)) {
                hint(EXTEND);
                return super.visitClassDeclaration(declaration, ctx);
            }

            J.ClassDeclaration visited = (J.ClassDeclaration) super.visitClassDeclaration(declaration, ctx);
            List<TypeTree> others = new ArrayList<>(visited.getImplements());
            others.removeIf(type -> FEATURE_PROVIDER.equals(nameOf(type.getType())));
            visited = visited.withImplements(others.isEmpty() ? null : others);
            maybeAddImport(EVENT_PROVIDER, null, false);
            maybeRemoveImport(FEATURE_PROVIDER);
            return JavaTemplate.builder("EventProvider")
                    .imports(EVENT_PROVIDER)
                    .javaParser(JavaParser.fromJavaVersion().dependsOn(STUBS))
                    .build()
                    .apply(updateCursor(visited), visited.getCoordinates().replaceExtendsClause());
        }

        private static boolean canExtendEventProvider(J.ClassDeclaration declaration) {
            return declaration.getKind() == J.ClassDeclaration.Kind.Type.Class
                    && declaration.getExtends() == null
                    && declaration.getImplements() != null
                    && declaration.getImplements().stream()
                            .anyMatch(type -> FEATURE_PROVIDER.equals(nameOf(type.getType())));
        }

        /** A base class in between may emit events, or may not be an EventProvider at all. */
        private static boolean isOrBecomesEventProvider(J.ClassDeclaration declaration) {
            return canExtendEventProvider(declaration)
                    || declaration.getExtends() != null
                            && EVENT_PROVIDER.equals(
                                    nameOf(declaration.getExtends().getType()));
        }

        @Override
        public J visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
            J.MethodDeclaration visited = (J.MethodDeclaration) super.visitMethodDeclaration(method, ctx);
            if (!isInitialize(method) || method.getBody() == null) {
                return visited;
            }
            Object type =
                    getCursor().getParentTreeCursor().getParentTreeCursor().getValue();
            if (!(type instanceof J.ClassDeclaration)
                    || !isOrBecomesEventProvider((J.ClassDeclaration) type)
                    || hasOtherEnds(method.getBody())
                    || emitsOrDelegates(((J.ClassDeclaration) type).getBody())) {
                hint(EMIT_BOTH);
                return visited;
            }
            maybeAddImport(EVENT_DETAILS, null, false);
            J.Identifier self = new J.Identifier(
                    Tree.randomId(),
                    Space.EMPTY,
                    Markers.EMPTY,
                    List.of(),
                    "this",
                    JavaType.ShallowClass.build(EVENT_PROVIDER),
                    null);
            J emitting = JavaTemplate.builder(
                            "#{any(" + EVENT_PROVIDER + ")}.emitProviderReady(ProviderEventDetails.builder().build());")
                    .imports(EVENT_DETAILS)
                    .javaParser(JavaParser.fromJavaVersion().dependsOn(STUBS))
                    .build()
                    .apply(
                            updateCursor(visited),
                            visited.getBody().getCoordinates().lastStatement(),
                            self);
            hint(EMIT_ERROR); // not before, the template replaces the cursor
            return emitting;
        }

        @Override
        public J visitMethodInvocation(J.MethodInvocation call, ExecutionContext ctx) {
            if (isInitialize(call.getMethodType())
                    && call.getSelect() instanceof J.Identifier
                    && "super".equals(((J.Identifier) call.getSelect()).getSimpleName())) {
                hint(SUPER);
            }
            if (isInitialize(call.getMethodType())
                    && call.getSelect() != null
                    && FEATURE_PROVIDER.equals(nameOf(call.getSelect().getType()))) {
                hint(CALL);
            }
            return super.visitMethodInvocation(call, ctx);
        }

        private static boolean isInitialize(J.MethodDeclaration method) {
            return isInitialize(method.getMethodType());
        }

        /** Not every method of that name, providers can have their own. */
        private static boolean isInitialize(JavaType.Method type) {
            return type != null && (INITIALIZE.matches(type) || INITIALIZE_DOMAIN.matches(type));
        }

        /** Whether the method can end before its last statement, or never gets past it. */
        private static boolean hasOtherEnds(J.Block body) {
            boolean[] found = {!canComplete(body)};
            new JavaIsoVisitor<Integer>() {
                @Override
                public J.Return visitReturn(J.Return statement, Integer unused) {
                    Cursor owner = getCursor()
                            .dropParentUntil(parent -> parent instanceof J.Lambda
                                    || parent instanceof J.ClassDeclaration
                                    || parent instanceof J.NewClass
                                    || parent == Cursor.ROOT_VALUE);
                    found[0] |= owner.isRoot();
                    return statement;
                }
            }.visit(body, 0);
            return found[0];
        }

        /** Whether code after the statement can be reached. A loop may run forever, so it counts as no. */
        private static boolean canComplete(Statement statement) {
            if (statement instanceof J.Block) {
                List<Statement> statements = ((J.Block) statement).getStatements();
                return statements.isEmpty() || canComplete(statements.get(statements.size() - 1));
            }
            if (statement instanceof J.Label) {
                return canComplete(((J.Label) statement).getStatement());
            }
            if (statement instanceof J.Synchronized) {
                return canComplete(((J.Synchronized) statement).getBody());
            }
            if (statement instanceof J.If) {
                J.If choice = (J.If) statement;
                return choice.getElsePart() == null
                        || canComplete(choice.getThenPart())
                        || canComplete(choice.getElsePart().getBody());
            }
            if (statement instanceof J.Try) {
                J.Try attempt = (J.Try) statement;
                return (attempt.getFinally() == null || canComplete(attempt.getFinally()))
                        && (canComplete(attempt.getBody())
                                || attempt.getCatches().stream().anyMatch(part -> canComplete(part.getBody())));
            }
            return !(statement instanceof J.Throw
                    || statement instanceof J.WhileLoop
                    || statement instanceof J.DoWhileLoop
                    || statement instanceof J.ForLoop
                    || statement instanceof J.Switch);
        }

        /** Whether the class emits events already, or calls an {@code initialize} that may do it. */
        private static boolean emitsOrDelegates(J.Block body) {
            boolean[] found = {false};
            new JavaIsoVisitor<Integer>() {
                @Override
                public J.MethodInvocation visitMethodInvocation(J.MethodInvocation call, Integer unused) {
                    found[0] |= EMIT.matches(call) || isInitialize(call.getMethodType());
                    return super.visitMethodInvocation(call, unused);
                }
            }.visit(body, 0);
            return found[0];
        }
    }
}
