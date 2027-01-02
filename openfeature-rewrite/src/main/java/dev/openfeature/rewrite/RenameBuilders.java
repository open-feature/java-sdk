package dev.openfeature.rewrite;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.NameTree;
import org.openrewrite.java.tree.TypeTree;
import org.openrewrite.java.tree.TypeUtils;

/**
 * Writes the builder types as in 2.0: {@code ProviderEvaluation.ProviderEvaluationBuilder<T, ?, ?>} becomes
 * {@code ProviderEvaluation.Builder<T>}. {@code ChangeType} can't drop type arguments, and it imports every
 * {@code Builder} by its simple name, which fails as soon as a file uses two of them.
 */
public class RenameBuilders extends Recipe {

    private static final String SDK = "dev.openfeature.sdk.";
    private static final String API = "dev.openfeature.api.";
    private static final String CORE = "dev.openfeature.core.";

    private static final Map<String, String> NAMES = Map.of(
            SDK + "ProviderEvaluation$ProviderEvaluationBuilder", API + "ProviderEvaluation$Builder",
            SDK + "FlagEvaluationDetails$FlagEvaluationDetailsBuilder", API + "FlagEvaluationDetails$Builder",
            SDK + "ProviderEventDetails$ProviderEventDetailsBuilder", API + "ProviderEventDetails$Builder",
            SDK + "EventDetails$EventDetailsBuilder", API + "EventDetails$Builder",
            SDK + "EvaluationEvent$EvaluationEventBuilder", API + "EvaluationEvent$Builder",
            SDK + "ImmutableMetadata$ImmutableMetadataBuilder", API + "ImmutableMetadata$Builder",
            SDK + "FlagEvaluationOptions$FlagEvaluationOptionsBuilder", API + "FlagEvaluationOptions$Builder",
            SDK + "HookContext$HookContextBuilder", API + "HookContext$Builder",
            SDK + "multiprovider.MultiProviderEvaluation$MultiProviderEvaluationBuilder",
                    CORE + "multiprovider.MultiProviderEvaluation$Builder");

    /** The builders with type arguments for Lombok only, and how many they have in 2.0. */
    private static final Map<String, Integer> ARGUMENTS = Map.of(
            SDK + "ProviderEvaluation$ProviderEvaluationBuilder", 1,
            SDK + "multiprovider.MultiProviderEvaluation$MultiProviderEvaluationBuilder", 1,
            SDK + "ProviderEventDetails$ProviderEventDetailsBuilder", 0,
            SDK + "EventDetails$EventDetailsBuilder", 0);

    @Override
    public String getDisplayName() {
        return "Name builder types as in 2.0";
    }

    @Override
    public String getDescription() {
        return "`X.XBuilder` becomes `X.Builder`, without the type arguments that only Lombok needs.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return new Visitor();
    }

    private static final class Visitor extends JavaVisitor<ExecutionContext> {

        @Override
        public J visitCompilationUnit(J.CompilationUnit file, ExecutionContext ctx) {
            J.CompilationUnit visited = (J.CompilationUnit) super.visitCompilationUnit(file, ctx);
            return visited.withImports(ListUtils.map(visited.getImports(), anImport -> {
                String name = anImport.getTypeName().replace('$', '.');
                if (anImport.isStatic()
                        || NAMES.keySet().stream()
                                .noneMatch(key -> key.replace('$', '.').equals(name))) {
                    return anImport;
                }
                maybeAddImport(name.substring(0, name.lastIndexOf('.')));
                return null;
            }));
        }

        @Override
        public J visitImport(J.Import anImport, ExecutionContext ctx) {
            return anImport;
        }

        @Override
        public J visitIdentifier(J.Identifier identifier, ExecutionContext ctx) {
            String name = nameOf(identifier.getType());
            if (!NAMES.containsKey(name) || !name.endsWith("$" + identifier.getSimpleName())) {
                return super.visitIdentifier(identifier, ctx);
            }
            String outer = outerName(name);
            J.FieldAccess access = TypeTree.build(outer.substring(outer.lastIndexOf('.') + 1) + ".Builder");
            return rename(
                    access.withTarget(access.getTarget().withType(JavaType.ShallowClass.build(outer)))
                            .withPrefix(identifier.getPrefix()),
                    JavaType.ShallowClass.build(NAMES.get(name)));
        }

        @Override
        public J visitParameterizedType(J.ParameterizedType type, ExecutionContext ctx) {
            String oldName = nameOf(type.getType());
            J.ParameterizedType visited = (J.ParameterizedType) super.visitParameterizedType(type, ctx);
            List<Expression> arguments = visited.getTypeParameters();
            if (!NAMES.containsKey(oldName) || arguments == null) {
                return visited;
            }
            JavaType.FullyQualified newType = JavaType.ShallowClass.build(NAMES.get(oldName));
            NameTree name = rename(visited.getClazz(), newType);
            int count = Math.min(arguments.size(), ARGUMENTS.getOrDefault(oldName, arguments.size()));
            if (count == 0) {
                return name.withPrefix(visited.getPrefix());
            }
            List<Expression> kept = arguments.subList(0, count);
            return visited.withClazz(name)
                    .withTypeParameters(kept)
                    .withType(new JavaType.Parameterized(
                            null,
                            newType,
                            kept.stream().map(Expression::getType).collect(Collectors.toList())));
        }

        @Override
        public J visitFieldAccess(J.FieldAccess access, ExecutionContext ctx) {
            String name = NAMES.get(nameOf(access.getType()));
            return name == null
                    ? super.visitFieldAccess(access, ctx)
                    : rename(access, JavaType.ShallowClass.build(name));
        }

        private static String outerName(String name) {
            return name.substring(0, name.indexOf('$'));
        }

        private static NameTree rename(NameTree tree, JavaType.FullyQualified type) {
            if (!(tree instanceof J.FieldAccess)) {
                return tree;
            }
            J.FieldAccess access = (J.FieldAccess) tree;
            return access.withName(access.getName().withSimpleName("Builder").withType(type))
                    .withType(type);
        }
    }

    private static String nameOf(JavaType type) {
        JavaType.FullyQualified named = TypeUtils.asFullyQualified(type);
        return named == null ? "" : named.getFullyQualifiedName();
    }
}
