package com.riskscanner;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.riskscanner.extractor.ProjectExtractor;
import com.riskscanner.model.ProjectAnalysisResult;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: java -jar java-code-analyzer.jar <project-path> [output-path]");
            System.exit(1);
        }

        Path projectPath = Paths.get(args[0]).toAbsolutePath();
        Path outputPath = args.length > 1
                ? Paths.get(args[1]).toAbsolutePath()
                : projectPath.resolve("analysis-output.json");

        if (!projectPath.toFile().exists()) {
            System.err.println("Project path does not exist: " + projectPath);
            System.exit(1);
        }

        System.out.println("[Analyzer] Starting analysis for: " + projectPath);
        System.out.println("[Analyzer] Output will be written to: " + outputPath);

        try {
            ProjectExtractor extractor = new ProjectExtractor(projectPath);
            ProjectAnalysisResult result = extractor.analyze();

            ObjectMapper mapper = new ObjectMapper();
            mapper.enable(SerializationFeature.INDENT_OUTPUT);
            mapper.writeValue(outputPath.toFile(), result);

            System.out.println("[Analyzer] Analysis complete.");
            System.out.println("[Analyzer] Classes analyzed: " + result.getClasses().size());
            System.out.println("[Analyzer] Call graph edges: " + result.getCallGraph().size());
            System.out.println("[Analyzer] Spring beans resolved: " + result.getSpringContext().getBeans().size());
        } catch (Exception e) {
            System.err.println("[Analyzer] Error during analysis: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
