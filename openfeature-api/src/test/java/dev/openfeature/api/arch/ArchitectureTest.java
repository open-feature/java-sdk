package dev.openfeature.api.arch;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

@AnalyzeClasses(packages = "dev.openfeature.api", importOptions = DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String API = "dev.openfeature.api";

    /**
     * Types no other public type mentions. They are here because users create, extend, call or catch them. A new type
     * that ends up in {@link #everyPublicTypeIsThereForUsers} either belongs on this list for such a reason, or is
     * implementation and has to be hidden.
     */
    private static final Set<String> USED_DIRECTLY = Set.of(
            "EventProvider",
            "ImmutableContext",
            "MutableContext",
            "ImmutableStructure",
            "MutableStructure",
            "ImmutableTrackingEventDetails",
            "MutableTrackingEventDetails",
            "BooleanHook",
            "StringHook",
            "IntegerHook",
            "LongHook",
            "DoubleHook",
            "ObjectHook",
            "Reason",
            "Telemetry",
            "ExceptionUtils");

    @ArchTest
    static final ArchRule dependsOnNoImplementation = classes()
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "org.slf4j..", "dev.openfeature.api..", "edu.umd.cs.findbugs.annotations..")
            .because("the SDK is found at runtime, and providers must not inherit dependencies from the API");

    @ArchTest
    static final ArchRule hasNoThreadPool = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.concurrent.Executors")
            .orShould()
            .dependOnClassesThat()
            .areAssignableTo("java.util.concurrent.Executor")
            .orShould()
            .dependOnClassesThat()
            .areAssignableTo("java.lang.Thread");

    @ArchTest
    static final ArchRule hasNoLock =
            noClasses().should().dependOnClassesThat().resideInAPackage("java.util.concurrent.locks..");

    @ArchTest
    static final ArchRule hasNoSynchronizedMethod = noMethods().should().haveModifier(JavaModifier.SYNCHRONIZED);

    @ArchTest
    static final ArchRule implementationsOfDataTypesAreHidden =
            classes().that().haveSimpleNameStartingWith("Default").should().notBePublic();

    @ArchTest
    static final ArchRule publicSignaturesMentionPublicTypesOnly = methods()
            .that()
            .areDeclaredInClassesThat()
            .arePublic()
            .and()
            .arePublic()
            .should(new ArchCondition<JavaMethod>("mention public types only") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    mentioned(method)
                            .filter(type -> type.getPackageName().startsWith(API))
                            .filter(type -> !isVisible(type))
                            .forEach(type -> events.add(SimpleConditionEvent.violated(
                                    method, method.getFullName() + " mentions " + type.getName())));
                }
            });

    @ArchTest
    static void everyPublicTypeIsThereForUsers(JavaClasses api) {
        Set<JavaClass> mentioned = new HashSet<>();
        for (JavaClass type : api) {
            if (isVisible(type)) {
                // a type that only appears in its own signatures does not count
                Stream.concat(type.getRawInterfaces().stream(), mentionedByPublicMembers(type))
                        .filter(other -> !other.equals(outermost(type)))
                        .forEach(mentioned::add);
            }
        }
        classes()
                .that()
                .arePublic()
                .and()
                .areTopLevelClasses()
                .and()
                .resideOutsideOfPackage(API + ".spi")
                .and()
                .areNotAssignableTo(Throwable.class)
                .and(describe("are not used directly", type -> !USED_DIRECTLY.contains(type.getSimpleName())))
                .should(new ArchCondition<>("be needed by another public type") {
                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        events.add(new SimpleConditionEvent(
                                type,
                                mentioned.contains(type),
                                type.getName() + " is public, but nothing in the public API needs it"));
                    }
                })
                .check(api);
    }

    private static Stream<JavaClass> mentionedByPublicMembers(JavaClass type) {
        return type.getMembers().stream()
                .filter(member -> member.getModifiers().contains(JavaModifier.PUBLIC))
                .flatMap(ArchitectureTest::mentioned);
    }

    private static Stream<JavaClass> mentioned(JavaMember member) {
        if (member instanceof JavaField) {
            return ((JavaField) member).getType().getAllInvolvedRawTypes().stream();
        }
        JavaCodeUnit codeUnit = (JavaCodeUnit) member;
        return Stream.concat(
                codeUnit.getReturnType().getAllInvolvedRawTypes().stream(),
                codeUnit.getParameterTypes().stream().flatMap(type -> type.getAllInvolvedRawTypes().stream()));
    }

    private static boolean isVisible(JavaClass type) {
        return outermost(type).getModifiers().contains(JavaModifier.PUBLIC)
                && type.getModifiers().contains(JavaModifier.PUBLIC);
    }

    private static JavaClass outermost(JavaClass type) {
        return type.getEnclosingClass().map(ArchitectureTest::outermost).orElse(type);
    }
}
