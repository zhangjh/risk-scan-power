package com.riskscanner.extractor;

import com.riskscanner.model.DependencyInfo;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * 从pom.xml或build.gradle中提取项目依赖信息
 */
public class DependencyExtractor {

    private final Path projectPath;

    public DependencyExtractor(Path projectPath) {
        this.projectPath = projectPath;
    }

    public List<DependencyInfo> extract() {
        List<DependencyInfo> dependencies = new ArrayList<>();

        Path pomFile = projectPath.resolve("pom.xml");
        if (Files.exists(pomFile)) {
            dependencies.addAll(extractFromPom(pomFile));
        }

        // 多模块项目：扫描子模块的pom
        try {
            Files.list(projectPath)
                    .filter(Files::isDirectory)
                    .map(dir -> dir.resolve("pom.xml"))
                    .filter(Files::exists)
                    .forEach(pom -> dependencies.addAll(extractFromPom(pom)));
        } catch (Exception e) {
            System.err.println("[Analyzer] Warning: Error scanning module poms: " + e.getMessage());
        }

        return dependencies;
    }

    private List<DependencyInfo> extractFromPom(Path pomFile) {
        List<DependencyInfo> deps = new ArrayList<>();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(pomFile.toFile());

            NodeList dependencyNodes = doc.getElementsByTagName("dependency");
            for (int i = 0; i < dependencyNodes.getLength(); i++) {
                Element depElement = (Element) dependencyNodes.item(i);
                DependencyInfo dep = new DependencyInfo();
                dep.setGroupId(getElementText(depElement, "groupId"));
                dep.setArtifactId(getElementText(depElement, "artifactId"));
                dep.setVersion(getElementText(depElement, "version"));
                dep.setScope(getElementText(depElement, "scope"));
                deps.add(dep);
            }
        } catch (Exception e) {
            System.err.println("[Analyzer] Warning: Failed to parse " + pomFile + ": " + e.getMessage());
        }
        return deps;
    }

    private String getElementText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() > 0) {
            return nodes.item(0).getTextContent().trim();
        }
        return null;
    }
}
