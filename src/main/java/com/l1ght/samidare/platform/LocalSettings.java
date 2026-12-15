package com.l1ght.samidare.platform;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Flat Samidare settings; never rewrite a malformed file, unrelated keys or comments. */
public final class LocalSettings {
    private static String key(String line) throws IOException {
        String entry=line.split("#",2)[0].trim();
        if (entry.isEmpty()) return null;
        if (!entry.matches("[A-Za-z0-9_-]+\\s*=\\s*.+")) throw new IOException("Expected a flat setting");
        return entry.split("=",2)[0].trim();
    }
    public static Map<String,String> read(Path file) throws IOException {
        Map<String,String> values=new HashMap<>();
        if (Files.notExists(file)) return values;
        for (String line : Files.readAllLines(file)) {
            String k=key(line);
            if (k!=null && values.putIfAbsent(k,line.split("#",2)[0].split("=",2)[1].trim())!=null) throw new IOException("Duplicate key: "+k);
        }
        return values;
    }
    public static void update(Path file, Map<String,String> changes) throws IOException {
        Files.createDirectories(file.getParent());
        read(file);
        var lines=new ArrayList<String>();var remaining=new TreeMap<>(changes);
        if (Files.exists(file)) for (var line:Files.readAllLines(file)) {
            String k=key(line);
            if (k!=null && remaining.containsKey(k)) line=k+" = "+remaining.remove(k)+(line.contains("#")?" "+line.substring(line.indexOf('#')):"");
            lines.add(line);
        }
        remaining.forEach((k,v)->lines.add(k+" = "+v));
        var tmp=Files.createTempFile(file.getParent(),"samidare-",".tmp");
        try {
            Files.write(tmp,lines);
            try { Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }
}
