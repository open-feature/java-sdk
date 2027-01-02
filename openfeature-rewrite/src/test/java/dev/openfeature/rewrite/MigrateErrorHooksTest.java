package dev.openfeature.rewrite;

import static org.openrewrite.java.Assertions.java;

import org.junit.jupiter.api.Test;

class MigrateErrorHooksTest implements RecipeTest {

    private static final String USE = "// OpenFeature 2.0: there is an exception only if one was thrown,"
            + " see exception(), errorCode() and errorMessage()\n";

    @Test
    void changesTheParameterAndTheMessage() {
        rewriteRun(java(
                "import dev.openfeature.sdk.Hook;\n"
                        + "import dev.openfeature.sdk.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A implements Hook<Boolean> {\n"
                        + "    @Override\n"
                        + "    public void error(HookContext<Boolean> ctx, Exception error, Map<String, Object> hints) {\n"
                        + "        System.out.println(ctx.getFlagKey() + error.getMessage());\n"
                        + "        new RuntimeException().getMessage();\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.ErrorDetails;\n"
                        + "import dev.openfeature.api.Hook;\n"
                        + "import dev.openfeature.api.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A implements Hook<Boolean> {\n"
                        + "    @Override\n"
                        + "    public void error(HookContext<Boolean> ctx, ErrorDetails<Boolean> error, Map<String, Object> hints) {\n"
                        + "        System.out.println(ctx.flagKey() + error.errorMessage());\n"
                        + "        new RuntimeException().getMessage();\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void marksOtherUsesOfTheException() {
        rewriteRun(java(
                "import dev.openfeature.sdk.Hook;\n"
                        + "import dev.openfeature.sdk.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A implements Hook {\n"
                        + "    public void error(HookContext ctx, Exception error, Map hints) {\n"
                        + "        error.printStackTrace();\n"
                        + "        Hook.super.error(ctx, error, hints);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.ErrorDetails;\n"
                        + "import dev.openfeature.api.Hook;\n"
                        + "import dev.openfeature.api.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A implements Hook {\n"
                        + "    public void error(HookContext ctx, ErrorDetails error, Map hints) {\n"
                        + "        " + USE
                        + "        error.printStackTrace();\n"
                        + "        Hook.super.error(ctx, error, hints);\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void marksCallsInTestsOfHooks() {
        rewriteRun(java(
                "import dev.openfeature.sdk.Hook;\n"
                        + "import dev.openfeature.sdk.HookContext;\n"
                        + "\n"
                        + "class A {\n"
                        + "    void a(Hook<String> hook, HookContext<String> ctx) {\n"
                        + "        hook.error(ctx, new RuntimeException(), null);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.Hook;\n"
                        + "import dev.openfeature.api.HookContext;\n"
                        + "\n"
                        + "class A {\n"
                        + "    void a(Hook<String> hook, HookContext<String> ctx) {\n"
                        + "        // OpenFeature 2.0: error() takes ErrorDetails, create it with ErrorDetails.builder()\n"
                        + "        hook.error(ctx, new RuntimeException(), null);\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void leavesOtherMethodsNamedError() {
        rewriteRun(java(
                "import dev.openfeature.sdk.Hook;\n"
                        + "\n"
                        + "class A implements Hook<String> {\n"
                        + "    void error(String text, Exception error, Object other) {\n"
                        + "        System.out.println(error.getMessage());\n"
                        + "        error(text, error, other);\n"
                        + "    }\n"
                        + "}\n",
                "import dev.openfeature.api.Hook;\n"
                        + "\n"
                        + "class A implements Hook<String> {\n"
                        + "    void error(String text, Exception error, Object other) {\n"
                        + "        System.out.println(error.getMessage());\n"
                        + "        error(text, error, other);\n"
                        + "    }\n"
                        + "}\n"));
    }

    @Test
    void leavesVariablesOfTheSameNameInInnerClasses() {
        String source = "import dev.openfeature.%1$s.Hook;\n"
                + "import dev.openfeature.%1$s.HookContext;\n"
                + "import java.util.Map;\n"
                + "\n"
                + "class A implements Hook<String> {\n"
                + "    public void error(HookContext<String> ctx, %2$s error, Map<String, Object> hints) {\n"
                + "        new Object() {\n"
                + "            void parameter(Exception error) {\n"
                + "                error.getMessage();\n"
                + "            }\n"
                + "\n"
                + "            void variable() {\n"
                + "                Exception error = new Exception();\n"
                + "                error.getMessage();\n"
                + "            }\n"
                + "\n"
                + "            void error(Exception error) {\n"
                + "                error.getMessage();\n"
                + "            }\n"
                + "\n"
                + "            String outer() {\n"
                + "                return error.%3$s();\n"
                + "            }\n"
                + "        };\n"
                + "    }\n"
                + "}\n";
        rewriteRun(java(
                String.format(source, "sdk", "Exception", "getMessage"),
                "import dev.openfeature.api.ErrorDetails;\n"
                        + String.format(source, "api", "ErrorDetails<String>", "errorMessage")));
    }

    @Test
    void leavesMethodsThatOnlyLookLikeIt() {
        rewriteRun(java(
                "import dev.openfeature.sdk.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A {\n"
                        + "    public void error(HookContext<String> ctx, Exception error, Map<String, Object> hints) {}\n"
                        + "}\n",
                "import dev.openfeature.api.HookContext;\n"
                        + "import java.util.Map;\n"
                        + "\n"
                        + "class A {\n"
                        + "    public void error(HookContext<String> ctx, Exception error, Map<String, Object> hints) {}\n"
                        + "}\n"));
    }
}
