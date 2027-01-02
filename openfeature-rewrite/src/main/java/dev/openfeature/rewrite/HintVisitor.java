package dev.openfeature.rewrite;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.tree.Comment;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Space;
import org.openrewrite.java.tree.Statement;
import org.openrewrite.java.tree.TextComment;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.Markers;

/**
 * Puts comments in front of code that has to be migrated by hand. A comment that is there already is not added again.
 */
abstract class HintVisitor extends JavaVisitor<ExecutionContext> {

    static final String PREFIX = "OpenFeature 2.0: ";

    private static final String HINTS = "hints";

    /** Adds a hint to the statement, field, method or class around the cursor. */
    final void hint(String hint) {
        Cursor cursor = getCursor();
        while (!isOnItsOwnLine(cursor)) {
            cursor = cursor.getParentTreeCursor();
        }
        add(hint, cursor);
    }

    /** Adds a hint to the first class of the file. Formatters drop comments between imports. */
    final void hintForFile(String hint) {
        add(hint, getCursor().dropParentUntil(J.CompilationUnit.class::isInstance));
    }

    private static void add(String hint, Cursor cursor) {
        cursor.<Set<String>>computeMessageIfAbsent(HINTS, key -> new LinkedHashSet<>())
                .add(hint);
    }

    private static boolean isOnItsOwnLine(Cursor cursor) {
        if (!(cursor.getValue() instanceof Statement)) {
            return false;
        }
        Object parent = cursor.getParentTreeCursor().getValue();
        return parent instanceof J.Block || parent instanceof J.Case || parent instanceof J.CompilationUnit;
    }

    @Override
    public J postVisit(J tree, ExecutionContext ctx) {
        Set<String> hints = getCursor().pollMessage(HINTS);
        if (hints == null) {
            return tree;
        }
        if (tree instanceof J.CompilationUnit) {
            J.CompilationUnit file = (J.CompilationUnit) tree;
            return file.withClasses(ListUtils.mapFirst(
                    file.getClasses(), first -> first.withPrefix(withHints(first.getPrefix(), hints))));
        }
        return tree.withPrefix(withHints(tree.getPrefix(), hints));
    }

    /** Puts the hints in front of other comments, so that Javadoc stays next to what it documents. */
    private static Space withHints(Space prefix, Set<String> hints) {
        String indent = "\n" + prefix.getIndent();
        List<Comment> comments = new ArrayList<>();
        for (String hint : hints) {
            boolean present = prefix.getComments().stream()
                    .anyMatch(comment -> comment instanceof TextComment
                            && ((TextComment) comment).getText().contains(hint));
            if (!present) {
                comments.add(new TextComment(false, " " + PREFIX + hint, indent, Markers.EMPTY));
            }
        }
        if (comments.isEmpty()) {
            return prefix;
        }
        comments.addAll(prefix.getComments());
        return prefix.withComments(comments);
    }

    static String nameOf(JavaType type) {
        JavaType.FullyQualified named = TypeUtils.asFullyQualified(type);
        return named == null ? "" : named.getFullyQualifiedName();
    }
}
