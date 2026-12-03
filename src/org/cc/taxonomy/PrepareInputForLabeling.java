package org.cc.taxonomy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PrepareInputForLabeling {
    private static final String TITLE_PREFIX = "Title: ";
    private static final String KEYWORDS_PREFIX = "Keywords: ";
    private static final String SOURCE_PREFIX = "Source: ";
    private static final Pattern ABSTRACT = fieldMarker("Abstract: ");
    private static final Pattern KEYWORDS = fieldMarker(KEYWORDS_PREFIX);
    private static final Pattern SOURCE = fieldMarker(SOURCE_PREFIX);
    private static final Pattern CLASSIFICATION = fieldMarker("Classification: ");
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();
    private static final TypeToken<Map<Integer, StoredCluster>> STORED_CLUSTERS = new TypeToken<>() {};

    public record ClusterInput(List<String> text, int size) {}

    // Older Gson versions can populate ordinary fields but cannot deserialize Java records.
    private static final class StoredCluster {
        private List<String> text;
        private Integer size;
    }

    /** Reads the labeling input keyed by fine cluster ID. */
    public static Map<Integer, ClusterInput> read(Path path) throws IOException {
        try (JsonReader reader = new JsonReader(Files.newBufferedReader(path))) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                throw new IOException("Expected a JSON object of fine clusters in " + path);
            }
            Map<Integer, StoredCluster> stored = GSON.getAdapter(STORED_CLUSTERS).read(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Unexpected trailing data in " + path);
            }
            Map<Integer, ClusterInput> clusters = new LinkedHashMap<>();
            for (var entry : stored.entrySet()) {
                StoredCluster cluster = entry.getValue();
                if (cluster == null || cluster.text == null || cluster.text.contains(null)
                        || cluster.size == null || cluster.size != cluster.text.size()) {
                    throw new IOException("Invalid labeling input for cluster " + entry.getKey() + " in " + path);
                }
                clusters.put(entry.getKey(), new ClusterInput(cluster.text, cluster.size));
            }
            return clusters;
        } catch (JsonParseException | IllegalStateException e) {
            throw new IOException("Could not read cluster labeling JSON from " + path, e);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 3) {
            throw new IllegalArgumentException(
                    "Usage: PrepareInputForLabeling [hierarchy.tsv [embedding-input.tsv [output.json]]]");
        }
        Path hierarchy = args.length >= 1 ? Path.of(args[0])
                : Path.of("src", "org", "cc", "taxonomy", "v20261201", "hierarchy.tsv");
        Path embeddingInput = Path.of(args.length >= 2 ? args[1] : "diva-embedding-input.tsv");
        Path output = Path.of(args.length >= 3 ? args[2] : "fine-cluster-labeling-input.json")
                .toAbsolutePath().normalize();
        if (Files.exists(output) && (Files.isSameFile(output, hierarchy) || Files.isSameFile(output, embeddingInput))) {
            throw new IOException("Labeling output must be a separate file: " + output);
        }

        Map<Integer, List<Long>> coarseClusterToPid = new HashMap<>();
        Map<Integer, List<Long>> fineClusterToPid = new TreeMap<>();
        readHierarchy(hierarchy, coarseClusterToPid, fineClusterToPid);
        Map<Long, String> pidToText = readPublicationTexts(embeddingInput);
        Map<Integer, ClusterInput> clusters = new TreeMap<>();

        for (var cluster : fineClusterToPid.entrySet()) {
            List<String> text = new ArrayList<>(cluster.getValue().size());
            for (long pid : cluster.getValue()) {
                String publication = pidToText.get(pid);
                if (publication == null) {
                    throw new IOException("Missing text for PID " + pid + " in fine cluster " + cluster.getKey());
                }
                if (!publication.isEmpty()) {
                    text.add(publication);
                }
            }
            clusters.put(cluster.getKey(), new ClusterInput(text, text.size()));
        }

        writeJson(output, clusters);
        int publications = clusters.values().stream().mapToInt(ClusterInput::size).sum();
        System.out.printf("Wrote %,d fine clusters and %,d publication texts to %s%n",
                clusters.size(), publications, output);
        System.out.printf("Coarse clusters: %d. Largest coarse cluster: %d. Largest fine cluster: %d.%n",
                coarseClusterToPid.size(), largestCluster(coarseClusterToPid), largestCluster(fineClusterToPid));
    }

    private static void readHierarchy(Path path, Map<Integer, List<Long>> coarse, Map<Integer, List<Long>> fine)
            throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            if (!"node\tdiva_id\tcoarse_cluster\tfine_cluster".equals(reader.readLine())) {
                throw new IOException("Unexpected hierarchy header in " + path);
            }
            Set<Long> pids = new HashSet<>();
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String[] parts = line.split("\t", -1);
                if (parts.length != 4) {
                    throw new IOException("Expected four columns in " + path + " at line " + lineNumber);
                }
                long pid = Long.parseLong(parts[1]);
                if (!pids.add(pid)) {
                    throw new IOException("Duplicate PID " + pid + " in " + path + " at line " + lineNumber);
                }
                coarse.computeIfAbsent(Integer.parseInt(parts[2]), k -> new ArrayList<>()).add(pid);
                fine.computeIfAbsent(Integer.parseInt(parts[3]), k -> new ArrayList<>()).add(pid);
            }
        }
    }

    private static Map<Long, String> readPublicationTexts(Path path) throws IOException {
        Map<Long, String> texts = new HashMap<>();
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                int tab = line.indexOf('\t');
                if (tab <= 0) {
                    throw new IOException("Expected a PID and text in " + path + " at line " + lineNumber);
                }
                long pid = Long.parseLong(line.substring(0, tab));
                String text = labelingText(line.substring(tab + 1));
                if (texts.putIfAbsent(pid, text) != null) {
                    throw new IOException("Duplicate PID " + pid + " in " + path + " at line " + lineNumber);
                }
            }
        }
        return texts;
    }

    private static String labelingText(String text) {
        // The producer writes fields in this order. Start from the end so a Keywords
        // heading inside an abstract does not displace a later publication keywords field.
        int classification = lastFieldStart(CLASSIFICATION, text, text.length());
        int source = lastFieldStart(SOURCE, text, classification);
        int keywords = lastFieldStart(KEYWORDS, text, source);
        StringJoiner selected = new StringJoiner(" ");
        if (text.startsWith(TITLE_PREFIX)) {
            Matcher abstractMarker = ABSTRACT.matcher(text).region(0, keywords);
            int titleEnd = abstractMarker.find() ? abstractMarker.start() : keywords;
            appendField(selected, text, TITLE_PREFIX, 0, titleEnd);
        }
        if (keywords < source) {
            appendField(selected, text, KEYWORDS_PREFIX, keywords, source);
        }
        if (source < classification) {
            appendField(selected, text, SOURCE_PREFIX, source, classification);
        }
        return selected.toString();
    }

    private static void appendField(StringJoiner selected, String text, String prefix, int start, int end) {
        String value = text.substring(start + prefix.length(), end).strip();
        if (!value.isEmpty()) {
            selected.add(prefix + value);
        }
    }

    private static Pattern fieldMarker(String prefix) {
        return Pattern.compile("(?:^|(?<=[.!?] ))" + Pattern.quote(prefix));
    }

    private static int lastFieldStart(Pattern field, String text, int end) {
        Matcher matcher = field.matcher(text).region(0, end);
        int start = end;
        while (matcher.find()) {
            start = matcher.start();
        }
        return start;
    }

    private static int largestCluster(Map<Integer, List<Long>> clusters) {
        return clusters.values().stream().mapToInt(List::size).max().orElse(0);
    }

    private static void writeJson(Path output, Map<Integer, ClusterInput> clusters) throws IOException {
        Path temporary = Files.createTempFile(output.getParent(), "fine-cluster-labeling-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(clusters, writer);
            }
            try {
                Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
