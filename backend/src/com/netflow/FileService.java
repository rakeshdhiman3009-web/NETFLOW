package com.netflow;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StreamTokenizer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** File handling: byte streams, character streams, StreamTokenizer, CSV import with validation. */
final class FileService {
    /** Result of a CSV import: how many rows were saved and why the other rows were rejected. */
    record ImportResult(int added, List<String> errors) { }

    private final DeviceService devices;
    private final IncidentService incidents;
    private final Repository repo;

    FileService(DeviceService devices, IncidentService incidents, Repository repo) {
        this.devices = devices;
        this.incidents = incidents;
        this.repo = repo;
    }

    // ------------------------------------------------------------------ byte streams

    /** Copies any file byte by byte (FileInputStream -> FileOutputStream). Returns the backup path. */
    Path backup(Path source) throws ImportException {
        if (!Files.isRegularFile(source)) throw new ImportException("File not found: " + source);
        Path target = Path.of(source + ".bak");
        byte[] buffer = new byte[4096];
        long total = 0;
        try (InputStream in = new BufferedInputStream(new FileInputStream(source.toFile()));
             OutputStream out = new BufferedOutputStream(new FileOutputStream(target.toFile()))) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                total += n;
            }
        } catch (IOException e) {
            throw new ImportException("Backup failed: " + e.getMessage(), e);
        }
        return target;
    }

    // ------------------------------------------------------------------ character streams

    /** Copies a text file line by line (FileReader -> BufferedReader, FileWriter -> BufferedWriter), upper-casing nothing. */
    int copyText(Path source, Path target) throws ImportException {
        if (!Files.isRegularFile(source)) throw new ImportException("File not found: " + source);
        int lines = 0;
        try (BufferedReader in = new BufferedReader(new FileReader(source.toFile(), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new FileWriter(target.toFile(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                out.write(line);
                out.newLine();
                lines++;
            }
        } catch (IOException e) {
            throw new ImportException("Copy failed: " + e.getMessage(), e);
        }
        return lines;
    }

    // ------------------------------------------------------------------ CSV import

    /** Expected columns: name,type,ip,location . Bad rows are reported, good rows are saved. */
    ImportResult importDevices(Path csv) throws ImportException {
        if (!Files.isRegularFile(csv)) throw new ImportException("File not found: " + csv);
        int added = 0;
        List<String> errors = new ArrayList<>();
        Set<String> seenIps = new HashSet<>();            // HashSet.add() returns false for a duplicate
        try (BufferedReader in = new BufferedReader(new FileReader(csv.toFile(), StandardCharsets.UTF_8))) {
            String header = in.readLine();
            if (header == null) throw new ImportException("The file is empty");
            int lineNo = 1;
            String line;
            while ((line = in.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                try {
                    List<String> c = splitCsv(line);
                    if (c.size() != 4) throw new IllegalArgumentException("expected 4 columns but found " + c.size());
                    DeviceType type = DeviceType.valueOf(c.get(1).strip().toUpperCase());
                    if (!seenIps.add(c.get(2))) throw new IllegalArgumentException("IP " + c.get(2) + " appears twice in this file");
                    devices.add(c.get(0), type, c.get(2), c.get(3));
                    added++;
                } catch (IllegalArgumentException | IllegalStateException e) {   // multi-catch: bad enum, bad IP, duplicate IP
                    errors.add("line " + lineNo + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new ImportException("Could not read " + csv + ": " + e.getMessage(), e);
        }
        return new ImportResult(added, errors);
    }

    /** Small CSV parser: handles commas inside "quoted, values" and doubled quotes. */
    static List<String> splitCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { cell.append('"'); i++; }
                else if (ch == '"') quoted = false;
                else cell.append(ch);
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',') {
                cells.add(cell.toString().strip());
                cell.setLength(0);
            } else {
                cell.append(ch);
            }
        }
        cells.add(cell.toString().strip());
        return cells;
    }

    // ------------------------------------------------------------------ StreamTokenizer

    /**
     * Runs a small script with StreamTokenizer. One command per line, '#' starts a comment:
     *   STATUS 3 OFFLINE
     *   INCIDENT "Cable cut in lab" HIGH 3
     *   NOTIFY "Maintenance tonight"
     */
    List<String> runScript(Path script, User actor) throws ImportException {
        if (!Files.isRegularFile(script)) throw new ImportException("File not found: " + script);
        List<String> log = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(script, StandardCharsets.UTF_8)) {
            StreamTokenizer st = new StreamTokenizer(reader);
            st.eolIsSignificant(true);
            st.commentChar('#');
            st.quoteChar('"');
            List<Object> tokens = new ArrayList<>();
            int lineNo = 1;
            while (true) {
                int t = st.nextToken();
                if (t == StreamTokenizer.TT_EOL || t == StreamTokenizer.TT_EOF) {
                    if (!tokens.isEmpty()) log.add("line " + lineNo + ": " + execute(tokens, actor));
                    tokens.clear();
                    if (t == StreamTokenizer.TT_EOF) break;
                    lineNo++;
                } else if (t == StreamTokenizer.TT_NUMBER) {
                    tokens.add((int) st.nval);                 // numbers arrive as double
                } else {
                    tokens.add(st.sval);                       // words and "quoted strings"
                }
            }
        } catch (IOException e) {
            throw new ImportException("Could not read " + script + ": " + e.getMessage(), e);
        }
        return log;
    }

    private String execute(List<Object> t, User actor) {
        try {
            String cmd = String.valueOf(t.get(0)).toUpperCase();
            switch (cmd) {
                case "STATUS" -> {
                    Device d = devices.require((Integer) t.get(1));
                    DeviceStatus s = DeviceStatus.valueOf(String.valueOf(t.get(2)).toUpperCase());
                    repo.update(d.withStatus(s));
                    return "device " + d.name() + " -> " + s;
                }
                case "INCIDENT" -> {
                    Severity sev = Severity.valueOf(String.valueOf(t.get(2)).toUpperCase());
                    Incident i = incidents.report(String.valueOf(t.get(1)), sev, (Integer) t.get(3), actor.id());
                    return "incident #" + i.id() + " created";
                }
                case "NOTIFY" -> {
                    repo.notify(String.valueOf(t.get(1)));
                    return "notification stored";
                }
                default -> { return "ERROR unknown command " + cmd; }
            }
        } catch (IndexOutOfBoundsException | ClassCastException e) {
            return "ERROR wrong arguments for " + t.get(0);
        } catch (IllegalArgumentException e) {
            return "ERROR " + e.getMessage();
        }
    }
}
