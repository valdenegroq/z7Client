package berny.client.staff;

import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Un archivo JSON por servidor: z7staff/<servidor>.json */
public final class StaffDatabase {
    public static class Data {
        public List<String> names = new ArrayList<>();
        public ServerAdapter adapter = new ServerAdapter();
        public boolean sound = true;
        public int minConfidence = 1;
        public List<DetectionEvidence> history = new ArrayList<>();
    }

    private final Path root, file;
    public final String server;
    public Data data = new Data();
    public boolean recovered;

    public StaffDatabase(Path root, String address) {
        this.root = root;
        server = address.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.-]", "_");
        file = root.resolve("z7staff").resolve(server + ".json");
        load();
    }

    private void load() {
        try {
            if (!Files.exists(file)) {
                for (String old : new String[]{"z7staff.txt", "z7staff-" + server + ".txt"})
                    if (Files.exists(root.resolve(old))) Files.readAllLines(root.resolve(old)).forEach(this::add);
                return;
            }
            Data d = new GsonBuilder().create().fromJson(Files.readString(file), Data.class);
            if (d == null || d.names == null || d.adapter == null || d.history == null) throw new IllegalStateException("incompleto");
            d.names.removeIf(Objects::isNull);
            d.history.removeIf(Objects::isNull);
            data = d;
        } catch (IOException | RuntimeException e) {
            recovered = true;
            data = new Data();
            try { Files.move(file, file.resolveSibling(server + ".corrupt"), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException x) { x.printStackTrace(); }
        }
    }

    public boolean add(String raw) {
        String n = raw.trim();
        if (!n.matches("\\w{1,16}") || data.names.stream().anyMatch(n::equalsIgnoreCase)) return false;
        return data.names.add(n);
    }

    public void record(DetectionEvidence e) {
        data.history.add(e);
        while (data.history.size() > 200) data.history.remove(0);
        save();
    }

    public void save() {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(server + ".tmp");
            Files.writeString(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(data));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { e.printStackTrace(); }
    }
}
