package dev.openfeature.rewrite;

import java.util.Set;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.TypeTree;

/**
 * Moves static imports to the 2.0 types. {@code ChangeType} loses {@code import static ErrorCode.*} if the file imports
 * {@code ErrorCode} as well.
 */
public class MoveStaticImports extends Recipe {

    private static final String SDK = "dev.openfeature.sdk.";

    /** The types that moved to the SDK module, the others are in the API. */
    private static final Set<String> CORE = Set.of(
            "MultiProviderHookExecutor",
            "NoOpProvider",
            "NoOpTransactionContextPropagator",
            "ThreadLocalTransactionContextPropagator");

    @Override
    public String getDisplayName() {
        return "Move static imports";
    }

    @Override
    public String getDescription() {
        return "Static imports of 1.x types, also with a wildcard, become imports of their successors.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaVisitor<>() {
            @Override
            public J visitImport(J.Import anImport, ExecutionContext ctx) {
                String type = anImport.getTypeName();
                String successor = anImport.isStatic() ? successor(type) : type;
                if (successor.equals(type)) {
                    return anImport;
                }
                J.FieldAccess name =
                        TypeTree.build(successor + "." + anImport.getQualid().getSimpleName());
                return anImport.withQualid(
                        name.withTarget(name.getTarget().withType(JavaType.ShallowClass.build(successor)))
                                .withPrefix(Space.SINGLE_SPACE));
            }
        };
    }

    /** The name in 2.0, or the same name if the type is not from 1.x or has no successor. */
    static String successor(String type) {
        String name = type.startsWith(SDK) ? type.substring(SDK.length()) : "";
        if (CORE.contains(name) || name.matches("(hooks\\.logging|multiprovider|providers\\.memory)\\.[A-Z]\\w*")) {
            return "dev.openfeature.core." + name;
        }
        return name.matches("(exceptions\\.)?[A-Z]\\w*") && !MarkManualSteps.isRemoved(type)
                ? "dev.openfeature.api." + name
                : type;
    }
}
