package com.riskscanner.extractor;

import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import com.riskscanner.model.*;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.stream.Collectors;

public class ProjectExtractor {

    private final Path projectPath;
    private final List<Path> sourceRoots = new ArrayList<>();
    private final Map<String, ClassInfo> classMap = new HashMap<>();
    private final Map<String, List<String>> callGraph = new HashMap<>();
    private final SpringContextResolver springResolver = new SpringContextResolver();

    public ProjectExtractor(Path projectPath) {
        this.projectPath = projectPath;
    }

    public ProjectAnalysisResult analyze() throws IOException {
        System.out.println("[Analyzer] Phase 1: Discovering source roots...");
        discoverSourceRoots();
        System.out.println("[Analyzer] Found " + sourceRoots.size() + " source root(s)");

        configureSymbolSolver();

        System.out.println("[Analyzer] Phase 2: Parsing Java files...");
        List<Path> javaFiles = collectJavaFiles();
        System.out.println("[Analyzer] Found " + javaFiles.size() + " Java file(s)");

        int totalLines = 0;
        int processed = 0;
        for (Path javaFile : javaFiles) {
            processed++;
            if (processed % 50 == 0) {
                System.out.println("[Analyzer] Parsing progress: " + processed + "/" + javaFiles.size());
            }
            try {
                CompilationUnit cu = StaticJavaParser.parse(javaFile);
                totalLines += cu.getEnd().map(p -> p.line).orElse(0);

                ClassExtractor classExtractor = new ClassExtractor(projectPath, javaFile);
                List<ClassInfo> classes = classExtractor.extract(cu);
                for (ClassInfo classInfo : classes) {
                    classMap.put(classInfo.getQualifiedName(), classInfo);
                }
            } catch (Exception e) {
                System.err.println("[Analyzer] Warning: Failed to parse " + javaFile + ": " + e.getMessage());
            }
        }

        System.out.println("[Analyzer] Phase 3: Resolving Spring context...");
        SpringContextInfo springContext = springResolver.resolve(classMap);

        System.out.println("[Analyzer] Phase 4: Building call graph...");
        CallGraphBuilder callGraphBuilder = new CallGraphBuilder(classMap, springContext);
        Map<String, List<String>> resolvedCallGraph = callGraphBuilder.build();

        System.out.println("[Analyzer] Phase 5: Detecting modules...");
        List<String> modules = detectModules();

        System.out.println("[Analyzer] Phase 6: Parsing dependencies...");
        List<DependencyInfo> dependencies = new DependencyExtractor(projectPath).extract();

        ProjectInfo projectInfo = new ProjectInfo();
        projectInfo.setName(projectPath.getFileName().toString());
        projectInfo.setBasePath(projectPath.toString());
        projectInfo.setModules(modules);
        projectInfo.setDependencies(dependencies);
        projectInfo.setTotalJavaFiles(javaFiles.size());
        projectInfo.setTotalLines(totalLines);

        ProjectAnalysisResult result = new ProjectAnalysisResult();
        result.setProject(projectInfo);
        result.setClasses(classMap);
        result.setCallGraph(resolvedCallGraph);
        result.setSpringContext(springContext);

        return result;
    }

    private void discoverSourceRoots() throws IOException {
        // 标准Maven/Gradle源码目录
        String[] standardPaths = {
                "src/main/java",
                "src/main/kotlin"
        };

        // 单模块项目
        for (String sp : standardPaths) {
            Path candidate = projectPath.resolve(sp);
            if (Files.isDirectory(candidate)) {
                sourceRoots.add(candidate);
            }
        }

        // 多模块项目: 查找子目录中的src/main/java
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(projectPath)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry)) {
                    for (String sp : standardPaths) {
                        Path candidate = entry.resolve(sp);
                        if (Files.isDirectory(candidate)) {
                            sourceRoots.add(candidate);
                        }
                    }
                }
            }
        }

        // 如果没找到标准目录，把项目根目录作为源码根
        if (sourceRoots.isEmpty()) {
            sourceRoots.add(projectPath);
        }
    }

    private void configureSymbolSolver() {
        CombinedTypeSolver combinedSolver = new CombinedTypeSolver();
        combinedSolver.add(new ReflectionTypeSolver());

        for (Path sourceRoot : sourceRoots) {
            combinedSolver.add(new JavaParserTypeSolver(sourceRoot));
        }

        JavaSymbolSolver symbolSolver = new JavaSymbolSolver(combinedSolver);
        ParserConfiguration config = new ParserConfiguration();
        config.setSymbolResolver(symbolSolver);
        StaticJavaParser.setConfiguration(config);
    }

    private List<Path> collectJavaFiles() throws IOException {
        List<Path> javaFiles = new ArrayList<>();
        for (Path sourceRoot : sourceRoots) {
            Files.walkFileTree(sourceRoot, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (file.toString().endsWith(".java")) {
                        // 排除测试文件
                        String relativePath = projectPath.relativize(file).toString();
                        if (!relativePath.contains("src/test/") && !relativePath.contains("src\\test\\")) {
                            javaFiles.add(file);
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        }
        return javaFiles;
    }

    private List<String> detectModules() {
        List<String> modules = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(projectPath)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry)) {
                    Path pom = entry.resolve("pom.xml");
                    Path gradle = entry.resolve("build.gradle");
                    Path gradleKts = entry.resolve("build.gradle.kts");
                    if (Files.exists(pom) || Files.exists(gradle) || Files.exists(gradleKts)) {
                        modules.add(entry.getFileName().toString());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("[Analyzer] Warning: Failed to detect modules: " + e.getMessage());
        }
        return modules;
    }
}
