package com.riskscanner.extractor;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.resolution.declarations.ResolvedMethodDeclaration;
import com.riskscanner.model.*;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class ClassExtractor {

    private final Path projectPath;
    private final Path filePath;

    public ClassExtractor(Path projectPath, Path filePath) {
        this.projectPath = projectPath;
        this.filePath = filePath;
    }

    public List<ClassInfo> extract(CompilationUnit cu) {
        List<ClassInfo> result = new ArrayList<>();
        String packageName = cu.getPackageDeclaration()
                .map(pd -> pd.getNameAsString())
                .orElse("");

        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(classDecl -> {
            ClassInfo classInfo = extractClass(classDecl, packageName);
            if (classInfo != null) {
                result.add(classInfo);
            }
        });

        return result;
    }

    private ClassInfo extractClass(ClassOrInterfaceDeclaration classDecl, String packageName) {
        ClassInfo info = new ClassInfo();

        String className = classDecl.getNameAsString();
        String qualifiedName = packageName.isEmpty() ? className : packageName + "." + className;

        info.setQualifiedName(qualifiedName);
        info.setPackageName(packageName);
        info.setFile(projectPath.relativize(filePath).toString());

        if (classDecl.isInterface()) {
            info.setType("interface");
        } else if (classDecl.isAbstract()) {
            info.setType("abstract_class");
        } else {
            info.setType("class");
        }

        info.setAnnotations(extractAnnotations(classDecl));
        info.setScope(determineScope(info.getAnnotations()));

        // 父类
        classDecl.getExtendedTypes().stream().findFirst()
                .ifPresent(ext -> info.setSuperClass(ext.getNameAsString()));

        // 接口
        info.setInterfaces(classDecl.getImplementedTypes().stream()
                .map(ClassOrInterfaceType::getNameAsString)
                .collect(Collectors.toList()));

        // 字段
        info.setFields(extractFields(classDecl));

        // 方法
        Map<String, MethodInfo> methods = new HashMap<>();
        classDecl.getMethods().forEach(method -> {
            MethodInfo methodInfo = extractMethod(method, qualifiedName);
            methods.put(method.getNameAsString(), methodInfo);
        });

        // 构造函数
        classDecl.getConstructors().forEach(constructor -> {
            MethodInfo methodInfo = extractConstructor(constructor, qualifiedName);
            methods.put("<init>", methodInfo);
        });

        info.setMethods(methods);
        info.setLineCount(classDecl.getEnd().map(p -> p.line).orElse(0)
                - classDecl.getBegin().map(p -> p.line).orElse(0) + 1);

        return info;
    }

    private List<FieldInfo> extractFields(ClassOrInterfaceDeclaration classDecl) {
        List<FieldInfo> fields = new ArrayList<>();
        classDecl.getFields().forEach(field -> {
            field.getVariables().forEach(variable -> {
                FieldInfo fieldInfo = new FieldInfo();
                fieldInfo.setName(variable.getNameAsString());
                fieldInfo.setType(field.getElementType().asString());
                fieldInfo.setAnnotations(extractAnnotations(field));
                fieldInfo.setModifiers(field.getModifiers().stream()
                        .map(m -> m.getKeyword().asString())
                        .collect(Collectors.toList()));
                fieldInfo.setMutable(!field.isFinal());
                variable.getInitializer().ifPresent(init ->
                        fieldInfo.setInitialValue(init.toString()));
                fields.add(fieldInfo);
            });
        });
        return fields;
    }

    private MethodInfo extractMethod(MethodDeclaration method, String ownerClass) {
        MethodInfo info = new MethodInfo();
        info.setName(method.getNameAsString());
        info.setSignature(method.getDeclarationAsString(true, true, true));
        info.setAnnotations(extractAnnotations(method));
        info.setModifiers(method.getModifiers().stream()
                .map(m -> m.getKeyword().asString())
                .collect(Collectors.toList()));
        info.setReturnType(method.getTypeAsString());

        // 参数
        info.setParameters(method.getParameters().stream().map(param -> {
            ParameterInfo pi = new ParameterInfo();
            pi.setName(param.getNameAsString());
            pi.setType(param.getTypeAsString());
            pi.setAnnotations(extractAnnotations(param));
            return pi;
        }).collect(Collectors.toList()));

        // 行范围
        int startLine = method.getBegin().map(p -> p.line).orElse(0);
        int endLine = method.getEnd().map(p -> p.line).orElse(0);
        info.setLineRange(new int[]{startLine, endLine});
        info.setLineCount(endLine - startLine + 1);

        // 源码
        info.setSourceCode(method.toString());

        // 方法调用
        info.setCalls(extractMethodCalls(method, ownerClass));

        // catch块
        info.setCatches(extractCatchBlocks(method));

        // 锁信息
        info.setLocks(extractLocks(method));

        // 循环信息
        info.setLoops(extractLoops(method, ownerClass));

        return info;
    }

    private MethodInfo extractConstructor(ConstructorDeclaration constructor, String ownerClass) {
        MethodInfo info = new MethodInfo();
        info.setName("<init>");
        info.setSignature(constructor.getDeclarationAsString(true, true, true));
        info.setAnnotations(extractAnnotations(constructor));
        info.setModifiers(constructor.getModifiers().stream()
                .map(m -> m.getKeyword().asString())
                .collect(Collectors.toList()));
        info.setReturnType("void");
        info.setSourceCode(constructor.toString());

        int startLine = constructor.getBegin().map(p -> p.line).orElse(0);
        int endLine = constructor.getEnd().map(p -> p.line).orElse(0);
        info.setLineRange(new int[]{startLine, endLine});
        info.setLineCount(endLine - startLine + 1);

        info.setCalls(extractMethodCalls(constructor, ownerClass));
        info.setCatches(extractCatchBlocks(constructor));

        return info;
    }

    private List<MethodCallInfo> extractMethodCalls(CallableDeclaration<?> method, String ownerClass) {
        List<MethodCallInfo> calls = new ArrayList<>();

        method.findAll(MethodCallExpr.class).forEach(callExpr -> {
            MethodCallInfo callInfo = new MethodCallInfo();
            callInfo.setMethodName(callExpr.getNameAsString());
            callInfo.setLine(callExpr.getBegin().map(p -> p.line).orElse(0));

            // 尝试解析调用目标的完整限定名
            String target = resolveCallTarget(callExpr, ownerClass);
            callInfo.setTarget(target);

            // scope表达式
            callExpr.getScope().ifPresent(scope ->
                    callInfo.setScopeExpression(scope.toString()));

            // 是否在循环内
            callInfo.setInLoop(isInsideLoop(callExpr));

            // 是否在try-catch内
            callInfo.setInTryCatch(isInsideTryCatch(callExpr));

            calls.add(callInfo);
        });

        return calls;
    }

    private String resolveCallTarget(MethodCallExpr callExpr, String ownerClass) {
        try {
            ResolvedMethodDeclaration resolved = callExpr.resolve();
            return resolved.getQualifiedName();
        } catch (Exception e) {
            // 符号解析失败时，使用scope推断
            String methodName = callExpr.getNameAsString();
            if (callExpr.getScope().isPresent()) {
                return callExpr.getScope().get().toString() + "." + methodName;
            }
            return ownerClass + "." + methodName;
        }
    }

    private List<CatchBlockInfo> extractCatchBlocks(CallableDeclaration<?> method) {
        List<CatchBlockInfo> catches = new ArrayList<>();

        method.findAll(CatchClause.class).forEach(catchClause -> {
            CatchBlockInfo catchInfo = new CatchBlockInfo();
            catchInfo.setExceptionType(catchClause.getParameter().getTypeAsString());
            catchInfo.setLine(catchClause.getBegin().map(p -> p.line).orElse(0));

            BlockStmt body = catchClause.getBody();
            catchInfo.setEmpty(body.getStatements().isEmpty());

            String bodyStr = body.toString();
            catchInfo.setHasRethrow(bodyStr.contains("throw "));
            catchInfo.setHasLogOnly(
                    (bodyStr.contains("log.") || bodyStr.contains("logger.") || bodyStr.contains("LOG."))
                            && !bodyStr.contains("throw ")
                            && body.getStatements().size() <= 2
            );
            catchInfo.setBodySnippet(bodyStr.length() > 500 ? bodyStr.substring(0, 500) : bodyStr);

            catches.add(catchInfo);
        });

        return catches;
    }

    private List<LockInfo> extractLocks(CallableDeclaration<?> method) {
        List<LockInfo> locks = new ArrayList<>();

        // synchronized块
        method.findAll(SynchronizedStmt.class).forEach(syncStmt -> {
            LockInfo lockInfo = new LockInfo();
            lockInfo.setLockType("synchronized");
            lockInfo.setLockObject(syncStmt.getExpression().toString());
            lockInfo.setLine(syncStmt.getBegin().map(p -> p.line).orElse(0));
            int start = syncStmt.getBegin().map(p -> p.line).orElse(0);
            int end = syncStmt.getEnd().map(p -> p.line).orElse(0);
            lockInfo.setBlockRange(new int[]{start, end});
            locks.add(lockInfo);
        });

        // Lock.lock() 调用
        method.findAll(MethodCallExpr.class).forEach(callExpr -> {
            String name = callExpr.getNameAsString();
            if ("lock".equals(name) || "tryLock".equals(name)) {
                LockInfo lockInfo = new LockInfo();
                lockInfo.setLockType("ReentrantLock");
                callExpr.getScope().ifPresent(scope ->
                        lockInfo.setLockObject(scope.toString()));
                lockInfo.setLine(callExpr.getBegin().map(p -> p.line).orElse(0));
                locks.add(lockInfo);
            }
        });

        return locks;
    }

    private List<LoopInfo> extractLoops(CallableDeclaration<?> method, String ownerClass) {
        List<LoopInfo> loops = new ArrayList<>();

        // for循环
        method.findAll(ForStmt.class).forEach(forStmt -> {
            LoopInfo loopInfo = new LoopInfo();
            loopInfo.setLoopType("for");
            loopInfo.setLine(forStmt.getBegin().map(p -> p.line).orElse(0));
            loopInfo.setCallsInLoop(extractCallsInNode(forStmt, ownerClass));
            loops.add(loopInfo);
        });

        // forEach循环
        method.findAll(ForEachStmt.class).forEach(forEachStmt -> {
            LoopInfo loopInfo = new LoopInfo();
            loopInfo.setLoopType("forEach");
            loopInfo.setLine(forEachStmt.getBegin().map(p -> p.line).orElse(0));
            loopInfo.setIterableExpression(forEachStmt.getIterable().toString());
            loopInfo.setCallsInLoop(extractCallsInNode(forEachStmt, ownerClass));
            loops.add(loopInfo);
        });

        // while循环
        method.findAll(WhileStmt.class).forEach(whileStmt -> {
            LoopInfo loopInfo = new LoopInfo();
            loopInfo.setLoopType("while");
            loopInfo.setLine(whileStmt.getBegin().map(p -> p.line).orElse(0));
            loopInfo.setCallsInLoop(extractCallsInNode(whileStmt, ownerClass));
            loops.add(loopInfo);
        });

        return loops;
    }

    private List<MethodCallInfo> extractCallsInNode(com.github.javaparser.ast.Node node, String ownerClass) {
        List<MethodCallInfo> calls = new ArrayList<>();
        node.findAll(MethodCallExpr.class).forEach(callExpr -> {
            MethodCallInfo callInfo = new MethodCallInfo();
            callInfo.setMethodName(callExpr.getNameAsString());
            callInfo.setLine(callExpr.getBegin().map(p -> p.line).orElse(0));
            callInfo.setTarget(resolveCallTarget(callExpr, ownerClass));
            callExpr.getScope().ifPresent(scope ->
                    callInfo.setScopeExpression(scope.toString()));
            callInfo.setInLoop(true);
            calls.add(callInfo);
        });
        return calls;
    }

    private boolean isInsideLoop(com.github.javaparser.ast.Node node) {
        com.github.javaparser.ast.Node parent = node.getParentNode().orElse(null);
        while (parent != null) {
            if (parent instanceof ForStmt || parent instanceof ForEachStmt
                    || parent instanceof WhileStmt || parent instanceof DoStmt) {
                return true;
            }
            parent = parent.getParentNode().orElse(null);
        }
        return false;
    }

    private boolean isInsideTryCatch(com.github.javaparser.ast.Node node) {
        com.github.javaparser.ast.Node parent = node.getParentNode().orElse(null);
        while (parent != null) {
            if (parent instanceof TryStmt) {
                return true;
            }
            parent = parent.getParentNode().orElse(null);
        }
        return false;
    }

    private List<String> extractAnnotations(NodeWithAnnotations<?> node) {
        return node.getAnnotations().stream()
                .map(a -> "@" + a.getNameAsString())
                .collect(Collectors.toList());
    }

    private String determineScope(List<String> annotations) {
        for (String ann : annotations) {
            if (ann.contains("Scope")) return "custom";
            if (ann.contains("RequestScope")) return "request";
            if (ann.contains("SessionScope")) return "session";
            if (ann.contains("Prototype")) return "prototype";
        }
        // Spring默认单例
        boolean isSpringBean = annotations.stream().anyMatch(a ->
                a.equals("@Service") || a.equals("@Component") || a.equals("@Repository")
                        || a.equals("@Controller") || a.equals("@RestController")
                        || a.equals("@Configuration"));
        return isSpringBean ? "singleton" : "unknown";
    }
}
