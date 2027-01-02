package dev.openfeature.rewrite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JContainer;
import org.openrewrite.java.tree.JRightPadded;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.Statement;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;

/**
 * Replaces the constructors of {@code ProviderEvaluation} and {@code FlagEvaluationDetails}, and the setters that
 * directly follow them, with the builder. 1.x has the builder as well, so the result is still 1.x code; other recipes
 * move it to 2.0.
 *
 * <p>Left alone is what can't be converted without a guess: raw types, anonymous subclasses, and setters anywhere else.
 * {@link MarkManualSteps} marks those.
 */
public class UseBuilders extends Recipe {

    private static final String SDK = "dev.openfeature.sdk.";
    private static final String PROVIDER_EVALUATION = SDK + "ProviderEvaluation";
    private static final String FLAG_EVALUATION_DETAILS = SDK + "FlagEvaluationDetails";

    /** The properties of each type in the order of the constructor arguments. */
    private static final Map<String, List<String>> PROPERTIES = Map.of(
            PROVIDER_EVALUATION,
            List.of("value", "variant", "reason", "errorCode", "errorMessage", "flagMetadata"),
            FLAG_EVALUATION_DETAILS,
            List.of("flagKey", "value", "variant", "reason", "errorCode", "errorMessage", "flagMetadata"));

    @Override
    public String getDisplayName() {
        return "Use builders instead of constructors and setters";
    }

    @Override
    public String getDescription() {
        return "`ProviderEvaluation` and `FlagEvaluationDetails` are immutable interfaces in 2.0.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.or(
                        new UsesType<>(PROVIDER_EVALUATION, false), new UsesType<>(FLAG_EVALUATION_DETAILS, false)),
                new Visitor());
    }

    private static final class Visitor extends JavaVisitor<ExecutionContext> {

        @Override
        public J visitBlock(J.Block block, ExecutionContext ctx) {
            List<Statement> statements = new ArrayList<>();
            List<Statement> original = block.getStatements();
            for (int i = 0; i < original.size(); i++) {
                Statement statement = original.get(i);
                J.NewClass constructor = initializer(statement);
                if (constructor != null) {
                    List<J.MethodInvocation> setters = settersAfter(original, i, constructor);
                    if (!setters.isEmpty()) {
                        // visitNewClass finds them here when it gets to the constructor
                        getCursor().putMessage(constructor.getId().toString(), setters);
                        i += setters.size();
                    }
                }
                statements.add(statement);
            }
            return super.visitBlock(
                    statements.size() == original.size() ? block : block.withStatements(statements), ctx);
        }

        @Override
        public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
            if (!isConvertible(newClass, getCursor())) {
                return super.visitNewClass(newClass, ctx);
            }
            StringBuilder code = new StringBuilder(
                    ((J.ParameterizedType) newClass.getClazz()).getClazz().printTrimmed(getCursor()));
            code.append(".<Object>builder()");

            List<Expression> values = new ArrayList<>();
            List<Expression> arguments = arguments(newClass);
            for (int i = 0; i < arguments.size(); i++) {
                append(code, PROPERTIES.get(typeName(newClass)).get(i), arguments.get(i), values, ctx);
            }
            List<J.MethodInvocation> setters =
                    getCursor().getNearestMessage(newClass.getId().toString());
            for (J.MethodInvocation setter : setters == null ? Collections.<J.MethodInvocation>emptyList() : setters) {
                append(code, property(setter), setter.getArguments().get(0), values, ctx);
            }
            code.append(values.isEmpty() && arguments.isEmpty() ? "" : "\n").append(".build()");

            JavaTemplate template = JavaTemplate.builder(code.toString())
                    .imports(typeName(newClass))
                    .javaParser(JavaParser.fromJavaVersion().dependsOn(Stubs.SOURCES))
                    .build();
            J builder = template.apply(getCursor(), newClass.getCoordinates().replace(), values.toArray());
            return withTypeArgument(builder, typeArgument(newClass, getCursor()));
        }

        /** Replaces the type argument of {@code builder()}, which the template can't know. */
        private static J withTypeArgument(J builder, Expression argument) {
            return new JavaVisitor<Integer>() {
                @Override
                public J visitMethodInvocation(J.MethodInvocation call, Integer unused) {
                    // only down the chain of calls, not into the arguments
                    return call.getSelect() instanceof J.MethodInvocation
                            ? call.withSelect((Expression) visitNonNull(call.getSelect(), unused))
                            : call.getPadding()
                                    .withTypeParameters(JContainer.build(List.of(JRightPadded.build(argument))));
                }
            }.visitNonNull(builder, 0);
        }

        /** Adds a call to the builder. An untyped parameter would not match, so null is written out. */
        private void append(
                StringBuilder code, String property, Expression value, List<Expression> values, ExecutionContext ctx) {
            boolean isNull = J.Literal.isLiteralValue(value, null);
            code.append("\n.").append(property).append(isNull ? "(null)" : "(#{any()})");
            if (!isNull) {
                values.add((Expression) visitNonNull(value, ctx));
            }
        }

        /**
         * The setters directly after the declaration of a variable, up to the first statement that is anything else.
         */
        private List<J.MethodInvocation> settersAfter(List<Statement> statements, int index, J.NewClass constructor) {
            J.VariableDeclarations.NamedVariable variable = ((J.VariableDeclarations) statements.get(index))
                    .getVariables()
                    .get(0);
            if (!isConvertible(constructor, new Cursor(getCursor(), statements.get(index)))) {
                return Collections.emptyList();
            }
            List<J.MethodInvocation> setters = new ArrayList<>();
            for (Statement next : statements.subList(index + 1, statements.size())) {
                if (!(next instanceof J.MethodInvocation)) {
                    break;
                }
                J.MethodInvocation call = (J.MethodInvocation) next;
                if (!isIdentifier(call.getSelect(), variable.getSimpleName())
                        || !call.getSimpleName().startsWith("set")
                        || call.getArguments().size() != 1
                        || !PROPERTIES.get(typeName(constructor)).contains(property(call))
                        || mentions(call.getArguments().get(0), variable.getSimpleName())
                        // a comment would be lost
                        || !call.getPrefix().getComments().isEmpty()) {
                    break;
                }
                setters.add(call);
            }
            return setters;
        }
    }

    /** The constructor call a statement initializes its only variable with, or null. */
    private static J.NewClass initializer(Statement statement) {
        if (!(statement instanceof J.VariableDeclarations)
                || ((J.VariableDeclarations) statement).getVariables().size() != 1) {
            return null;
        }
        Expression value =
                ((J.VariableDeclarations) statement).getVariables().get(0).getInitializer();
        return value instanceof J.NewClass ? (J.NewClass) value : null;
    }

    private static boolean isConvertible(J.NewClass newClass, Cursor cursor) {
        List<String> properties = PROPERTIES.get(typeName(newClass));
        int arguments = arguments(newClass).size();
        return properties != null
                && newClass.getBody() == null
                && newClass.getClazz() instanceof J.ParameterizedType
                && (arguments == 0 || arguments == properties.size())
                && typeArgument(newClass, cursor) != null;
    }

    private static String typeName(J.NewClass newClass) {
        return nameOf(newClass.getType());
    }

    private static String nameOf(JavaType type) {
        JavaType.FullyQualified named = TypeUtils.asFullyQualified(type);
        return named == null ? "" : named.getFullyQualifiedName();
    }

    private static List<Expression> arguments(J.NewClass newClass) {
        return newClass.getArguments().stream()
                .filter(argument -> !(argument instanceof J.Empty))
                .collect(Collectors.toList());
    }

    /**
     * The type argument: as written, or of the variable or method the object goes to, or what the compiler inferred
     * for a diamond. Null if none of them says it clearly.
     */
    private static Expression typeArgument(J.NewClass newClass, Cursor cursor) {
        Expression written = writtenArgument(newClass.getClazz());
        if (written == null) {
            written = writtenArgument(expectedType(newClass, cursor));
        }
        if (written != null) {
            return (Expression) written.withPrefix(Space.EMPTY);
        }
        JavaType.Parameterized inferred = TypeUtils.asParameterized(newClass.getType());
        return inferred == null || inferred.getTypeParameters().size() != 1
                ? null
                : asSource(inferred.getTypeParameters().get(0));
    }

    /** The type of the variable or the method the new object is assigned to or returned from, or null. */
    private static TypeTree expectedType(J.NewClass newClass, Cursor cursor) {
        Iterator<Object> path = cursor.getPath(J.class::isInstance);
        while (path.hasNext()) {
            Object parent = path.next();
            if (parent instanceof J.VariableDeclarations) {
                return initializer((Statement) parent) == newClass
                        ? ((J.VariableDeclarations) parent).getTypeExpression()
                        : null;
            }
            if (parent instanceof J.Return && ((J.Return) parent).getExpression() == newClass) {
                while (path.hasNext()) {
                    parent = path.next();
                    if (parent instanceof J.MethodDeclaration) {
                        return ((J.MethodDeclaration) parent).getReturnTypeExpression();
                    }
                    if (parent instanceof J.Lambda) {
                        return null;
                    }
                }
            }
            if (parent instanceof Statement && parent != newClass) {
                return null;
            }
        }
        return null;
    }

    private static Expression writtenArgument(TypeTree type) {
        if (!(type instanceof J.ParameterizedType)
                || ((J.ParameterizedType) type).getTypeParameters() == null
                || !PROPERTIES.containsKey(nameOf(type.getType()))) {
            return null;
        }
        Expression argument = ((J.ParameterizedType) type).getTypeParameters().get(0);
        return argument instanceof J.Empty || argument instanceof J.Wildcard ? null : argument;
    }

    /** Simple classes only. Object is left out, because OpenRewrite also reports it when it doesn't know better. */
    private static Expression asSource(JavaType type) {
        if (!(type instanceof JavaType.Class) || TypeUtils.isObject(type)) {
            return null;
        }
        JavaType.Class named = (JavaType.Class) type;
        String name = "java.lang".equals(named.getPackageName())
                ? named.getClassName()
                : named.getFullyQualifiedName().replace('$', '.');
        Expression source = TypeTree.build(name);
        return source.withType(named);
    }

    private static String property(J.MethodInvocation setter) {
        String name = setter.getSimpleName();
        return name.length() < 4 ? "" : Character.toLowerCase(name.charAt(3)) + name.substring(4);
    }

    private static boolean isIdentifier(Expression expression, String name) {
        return expression instanceof J.Identifier
                && ((J.Identifier) expression).getSimpleName().equals(name);
    }

    private static boolean mentions(Expression expression, String name) {
        boolean[] found = {false};
        new JavaVisitor<Integer>() {
            @Override
            public J visitIdentifier(J.Identifier identifier, Integer unused) {
                found[0] |= identifier.getSimpleName().equals(name);
                return identifier;
            }
        }.visit(expression, 0);
        return found[0];
    }
}
