package dev.openfeature.rewrite;

import java.util.ArrayList;
import java.util.List;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JContainer;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.Statement;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.marker.Markers;

/**
 * Gives the {@code error} method of hooks the {@code ErrorDetails} instead of the exception.
 *
 * <p>{@code error.getMessage()} becomes {@code error.errorMessage()}, which has the same value. Everything else that
 * uses the exception gets a hint, because in 2.0 there isn't always one. So do calls of {@code error}, which are
 * usually in tests of hooks.
 */
public class MigrateErrorHooks extends Recipe {

    private static final String HOOK = "dev.openfeature.sdk.Hook";
    private static final String ERROR_DETAILS = "dev.openfeature.api.ErrorDetails";

    private static final MethodMatcher ERROR = new MethodMatcher(
            HOOK + " error(dev.openfeature.sdk.HookContext, java.lang.Exception, java.util.Map)", true);
    private static final MethodMatcher GET_MESSAGE = new MethodMatcher("java.lang.Throwable getMessage()", true);

    private static final String USE =
            "there is an exception only if one was thrown, see exception(), errorCode() and errorMessage()";
    private static final String CALL = "error() takes ErrorDetails, create it with ErrorDetails.builder()";

    @Override
    public String getDisplayName() {
        return "Give error hooks the error details";
    }

    @Override
    public String getDescription() {
        return "`Hook.error` gets `ErrorDetails` instead of an exception.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.or(new UsesType<>("dev.openfeature.sdk.*", false), new UsesType<>(HOOK, true)),
                new Visitor());
    }

    private static final class Visitor extends HintVisitor {
        private static final String PARAMETER = "error parameter";

        @Override
        public J visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
            J.ClassDeclaration enclosing = getCursor().firstEnclosing(J.ClassDeclaration.class);
            if (!isErrorStage(method, enclosing)) {
                return super.visitMethodDeclaration(method, ctx);
            }
            J.VariableDeclarations parameter =
                    (J.VariableDeclarations) method.getParameters().get(1);
            getCursor().putMessage(PARAMETER, parameter.getVariables().get(0).getVariableType());
            J.MethodDeclaration visited = (J.MethodDeclaration) super.visitMethodDeclaration(method, ctx);

            List<Statement> parameters = new ArrayList<>(visited.getParameters());
            parameters.set(1, withErrorDetails((J.VariableDeclarations) parameters.get(1), parameters.get(0)));
            JavaType.Method type = visited.getMethodType();
            if (type != null) {
                List<JavaType> types = new ArrayList<>(type.getParameterTypes());
                types.set(1, JavaType.ShallowClass.build(ERROR_DETAILS));
                type = type.withParameterTypes(types);
            }
            maybeAddImport(ERROR_DETAILS, null, false);
            return visited.withParameters(parameters)
                    .withMethodType(type)
                    .withName(visited.getName().withType(type));
        }

        private static boolean isErrorStage(J.MethodDeclaration method, J.ClassDeclaration enclosing) {
            return enclosing != null && method.getMethodType() != null && ERROR.matches(method.getMethodType());
        }

        @Override
        public J visitMethodInvocation(J.MethodInvocation call, ExecutionContext ctx) {
            if (GET_MESSAGE.matches(call) && isParameter(call.getSelect())) {
                JavaType.FullyQualified details = JavaType.ShallowClass.build(ERROR_DETAILS);
                JavaType.Method type = call.getMethodType() == null
                        ? null
                        : call.getMethodType().withDeclaringType(details).withName("errorMessage");
                return call.withSelect(call.getSelect().withType(details))
                        .withName(call.getName().withSimpleName("errorMessage").withType(type))
                        .withMethodType(type);
            }
            if (ERROR.matches(call)) {
                if (isParameter(call.getArguments().get(1))) {
                    return call; // passes on what it got
                }
                hint(CALL);
            }
            return super.visitMethodInvocation(call, ctx);
        }

        @Override
        public J visitIdentifier(J.Identifier identifier, ExecutionContext ctx) {
            boolean isDeclaration =
                    getCursor().getParentTreeCursor().getValue() instanceof J.VariableDeclarations.NamedVariable;
            if (!isDeclaration && isParameter(identifier)) {
                hint(USE);
            }
            return super.visitIdentifier(identifier, ctx);
        }

        /** Whether this is the exception the method got, and not something else of the same name. */
        private boolean isParameter(Expression expression) {
            JavaType.Variable parameter = getCursor().getNearestMessage(PARAMETER);
            if (parameter == null || !(expression instanceof J.Identifier)) {
                return false;
            }
            JavaType.Variable used = ((J.Identifier) expression).getFieldType();
            return used != null
                    && used.getName().equals(parameter.getName())
                    && isSameMethod(used.getOwner(), parameter.getOwner());
        }

        /** A class inside the method can have methods with a parameter or variable of the same name. */
        private static boolean isSameMethod(JavaType first, JavaType second) {
            return first instanceof JavaType.Method
                    && second instanceof JavaType.Method
                    && ((JavaType.Method) first).getName().equals(((JavaType.Method) second).getName())
                    && nameOf(((JavaType.Method) first).getDeclaringType())
                            .equals(nameOf(((JavaType.Method) second).getDeclaringType()));
        }

        /** Changes the type to {@code ErrorDetails}, with the type argument of the hook context. */
        private static J.VariableDeclarations withErrorDetails(J.VariableDeclarations error, Statement context) {
            Space prefix = error.getTypeExpression().getPrefix();
            JavaType type = JavaType.ShallowClass.build(ERROR_DETAILS);
            J.Identifier name =
                    new J.Identifier(Tree.randomId(), prefix, Markers.EMPTY, List.of(), "ErrorDetails", type, null);
            TypeTree contextType = ((J.VariableDeclarations) context).getTypeExpression();
            if (!(contextType instanceof J.ParameterizedType)) {
                return error.withTypeExpression(name);
            }
            JContainer<Expression> arguments =
                    ((J.ParameterizedType) contextType).getPadding().getTypeParameters();
            return error.withTypeExpression(new J.ParameterizedType(
                    Tree.randomId(), prefix, Markers.EMPTY, name.withPrefix(Space.EMPTY), arguments, type));
        }
    }
}
