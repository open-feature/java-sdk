package dev.openfeature.rewrite;

import java.util.List;
import java.util.Set;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Recipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.style.ImportLayoutStyle;
import org.openrewrite.java.tree.J;
import org.openrewrite.style.NamedStyles;

/**
 * Keeps {@code ChangeType} from turning five imports of {@code dev.openfeature.api} into one with a wildcard, which it
 * does if it finds no other style in the sources. Changes nothing but the style of files that are about to change.
 */
public class KeepSingleImports extends Recipe {

    private static final int NEVER = 999;

    private static final NamedStyles STYLE = new NamedStyles(
            Tree.randomId(),
            KeepSingleImports.class.getName(),
            "Single imports",
            "No wildcard imports",
            Set.of(),
            List.of(new ImportLayoutStyle(NEVER, NEVER, null, null)));

    @Override
    public String getDisplayName() {
        return "Keep single imports";
    }

    @Override
    public String getDescription() {
        return "Sets the style OpenRewrite uses for the imports it adds in this run. The sources stay as they are.";
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaVisitor<>() {
            @Override
            public J visitCompilationUnit(J.CompilationUnit file, ExecutionContext ctx) {
                return file.getImports().stream().anyMatch(KeepSingleImports::willChange)
                        ? file.withMarkers(file.getMarkers().addIfAbsent(STYLE))
                        : file;
            }
        };
    }

    private static boolean willChange(J.Import anImport) {
        String name = anImport.getTypeName();
        return name.startsWith("dev.openfeature.sdk.") && !MarkManualSteps.isRemoved(name);
    }
}
