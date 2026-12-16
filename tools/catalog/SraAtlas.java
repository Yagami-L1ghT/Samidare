/* Build-only compiler. No game classes, client mixins or per-frame UV transforms. */
import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Trim unused bottom rows only. Keeping the origin, width and binary V scale fixed
 * makes every supported face's original texel address exactly recoverable. */
public final class SraAtlas {
    static final String ASSETS = "assets/samidare/", MODELS = ASSETS + "models/", TEX = ASSETS + "textures/";
    static final String MANIFEST = ASSETS + "sra_atlas.json";
    static final String GEOMETRY = "data/samidare/urban_city/";
    static final int GUARD = 16; // A complete extra texel at mip 4.
    // Opt in audited model families only. In particular: no tiled floors, font sheets,
    // OBJ, moving screen coordinates, inherited reskins, roof region tests or masonry.
    static final Set<String> FAMILIES = Set.of("appliance", "bus", "city_015", "civic", "furniture",
            "home", "konbini", "landscape", "restaurant", "road", "sign", "street", "structure",
            "tabletop", "tram", "urban_city", "ground_litter", "park");
    // These families also contain inherited materials and moving parts. Only these
    // static pages opt in, still subject to the same per-face and mip guard checks.
    static final Set<String> STATIC_PAGES = Set.of("torii/granite", "torii/vermilion",
            "door/entrance_glazing", "glass/curtain", "heisei_futurism/cube/glazing", "rail/rail");
    static final String VERMILION = "samidare:block/torii/vermilion", GRANITE = "samidare:block/torii/granite";
    static final Set<String> FIXED = Set.of("structure/eave", "structure/roof", "tram/station_sign_paper",
            "tabletop/number_faces", "tabletop/table_number", "sign/screen");
    static final class Page {
        final int size;
        int height;
        boolean touched, blocked;
        Page(int size, int height) { this.size = size; this.height = height; }
        void sample(double u, double v, double units) {
            touched = true;
            if (!(u >= 0 && v >= 0 && u <= units && v <= units)) { blocked = true; return; }
            while (height < size && v * size > (height - GUARD) * units) height *= 2;
        }
        boolean active() { return !blocked && touched && height < size; }
    }

    private final Path root, out;
    private final Map<String,Page> pages = new TreeMap<>();
    private final Set<String> locked = new HashSet<>(), inherited = new HashSet<>();
    private final Set<String> models = new TreeSet<>(), changed = new TreeSet<>();
    private final Map<Integer,String> urban = new HashMap<>();
    private final List<String> geometry = new ArrayList<>();
    private final Gson gson = new GsonBuilder().disableHtmlEscaping().create();

    SraAtlas(Path root, Path out) { this.root = root; this.out = out; }
    Path output(String name) throws IOException {
        Path path = out.resolve(name);
        Files.createDirectories(path.getParent());
        return path;
    }
    List<String> files(String dir, String suffix) throws IOException {
        if (!Files.isDirectory(root.resolve(dir))) return List.of();
        try (var stream = Files.walk(root.resolve(dir))) {
            return stream.filter(p -> p.toString().endsWith(suffix))
                    .map(p -> root.relativize(p).toString().replace('\\','/')).sorted().toList();
        }
    }
    BufferedImage read(String name) throws IOException {
        try (var in = Files.newInputStream(root.resolve(name))) {
            var image = ImageIO.read(in);
            if (image == null) throw new IOException("Invalid image: " + name);
            return image;
        }
    }
    static int bottom(BufferedImage img) {
        int size = img.getWidth();
        // Check all four components, including hidden RGB. Do not trim a blank image:
        // a transparent texel in a nonempty image must also survive for the mip generator.
        for (int y = size - 1; y >= 0; y--) {
            for (int x = 0; x < size; x++) {
                if (img.getRGB(x, y) == 0) continue;
                int h = size;
                while (h / 2 >= y + 1 + GUARD) h /= 2;
                return h;
            }
        }
        return size;
    }
    void candidates() throws IOException {
        for (String file : files(TEX + "item/", ".png")) {
            if (file.endsWith("_n.png") || file.endsWith("_s.png")) throw new IOException("Reserved PBR name: " + file);
        }
        for (String file : files(TEX + "block/", ".png")) {
            String key = file.substring(TEX.length(), file.length()-4), name = key.substring(6);
            if (name.endsWith("_n") || name.endsWith("_s")) throw new IOException("Reserved PBR name: " + key);
            int slash = name.indexOf('/');
            if (slash < 0 || (!FAMILIES.contains(name.substring(0,slash)) && !STATIC_PAGES.contains(name)) || FIXED.contains(name)
                    || Files.exists(root.resolve(file + ".mcmeta"))) continue;
            try (var in = new DataInputStream(Files.newInputStream(root.resolve(file)))) {
                in.skipNBytes(16);
                int w = in.readInt(), h = in.readInt();
                if (w != h || w < 64 || w > 512 || Integer.bitCount(h) != 1
                        || in.readUnsignedByte() != 8 || in.readUnsignedByte() != 6) continue;
            }
            var img = read(file);
            int target = bottom(img);
            if (target < img.getHeight()) pages.put("samidare:" + key, new Page(img.getHeight(), target));
        }
        // Stone torii inherit exactly the red torii's UVs. Treat both as ONE decision:
        // largest required height wins, and either page can veto both crops.
        var red = pages.get(VERMILION);
        var stone = pages.get(GRANITE);
        if (red == null || stone == null || red.size != stone.size) {
            pages.remove(VERMILION);
            pages.remove(GRANITE);
        } else {
            red.height = Math.max(red.height, stone.height);
            pages.put(GRANITE, red);
        }
    }
    void states(JsonElement node) {
        if (node.isJsonArray()) { for (var e : node.getAsJsonArray()) states(e); }
        if (node.isJsonObject()) {
            var obj = node.getAsJsonObject();
            if (obj.has("uvlock") && obj.get("uvlock").getAsBoolean() && obj.has("model"))
                locked.add(obj.get("model").getAsString());
            for (var e : obj.entrySet()) states(e.getValue());
        }
    }
    static String text(JsonObject obj, String key) { return obj.has(key) ? obj.get(key).getAsString() : ""; }
    static String texture(Map<String,String> slots, String key) {
        for (int i=0; i<=slots.size() && key.startsWith("#"); i++) key=slots.getOrDefault(key.substring(1), "");
        return key.startsWith("#") ? "" : key;
    }
    void block(Map<String,String> slots) {
        for (var key : slots.values()) {
            Page page = pages.get(texture(slots,key));
            if (page != null) page.blocked = true;
        }
    }
    // Vanilla UV is in sixteenths, city_fixture UV in normalized units. Only V changes.
    boolean point(Page page, JsonArray coords, int offset, int units, boolean write) {
        if (page == null || page.blocked) return false;
        double u = coords.get(offset).getAsDouble(), v = coords.get(offset+1).getAsDouble();
        if (!write) { page.sample(u,v,units); return true; }
        if (!page.active()) return false;
        double mapped = v * (page.size / page.height);
        if ((float)mapped * page.height != (float)v * page.size) throw new IllegalStateException("Lossy UV");
        coords.set(offset+1, new JsonPrimitive(mapped));
        return true;
    }
    boolean visit(JsonObject obj, Map<String,String> parentSlots, boolean unsafe, boolean write) {
        Map<String,String> slots = new HashMap<>(parentSlots);
        if (obj.has("textures")) for (var e : obj.getAsJsonObject("textures").entrySet())
            if (e.getValue().isJsonPrimitive()) slots.put(e.getKey(), e.getValue().getAsString());
        String parent = text(obj,"parent"), loader = text(obj,"loader");
        if (!parent.isEmpty() && !parent.equals("block/block") && !parent.equals("minecraft:block/block")
                && !parent.startsWith("samidare:")) unsafe = true;
        if (parent.startsWith("samidare:") && (!slots.isEmpty() || unsafe)) {
            if (!write) inherited.add(parent);
            unsafe = true;
        }
        if (unsafe || !Set.of("", "neoforge:elements", "neoforge:composite", "samidare:city_fixture",
                "samidare:urban_part").contains(loader)) {
            if (!write) {
                block(slots);
                if (obj.has("children")) for (var child : obj.getAsJsonObject("children").entrySet())
                    visit(child.getValue().getAsJsonObject(),slots,true,false);
            }
            return false;
        }
        boolean used = false;
        if (loader.equals("samidare:city_fixture")) {
            for (var entry : obj.getAsJsonArray("quads")) {
                var q = entry.getAsJsonArray();
                if (q.size()!=23) throw new IllegalStateException("Unknown fixture vertex layout");
                var page = pages.get(texture(slots,"#atlas"+q.get(0).getAsInt()));
                for (int i=6; i<23; i+=5) used |= point(page,q,i,1,write);
            }
        } else if (loader.equals("samidare:urban_part")) {
            for (var entry : slots.entrySet()) {
                if (!entry.getKey().startsWith("page")) continue;
                String key = texture(slots,entry.getValue());
                var page = pages.get(key);
                if (page != null && !key.equals(urban.get(Integer.parseInt(entry.getKey().substring(4)))))
                    page.blocked = true;
            }
        } else if (obj.has("elements")) {
            for (var element : obj.getAsJsonArray("elements")) {
                for (var side : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    var face = side.getValue().getAsJsonObject();
                    String key = texture(slots,text(face,"texture"));
                    if (key.isEmpty()) { if (!write) block(slots); continue; }
                    var page = pages.get(key);
                    if (page==null) continue;
                    if (!face.has("uv")) { if (!write) page.blocked=true; continue; }
                    var uv = face.getAsJsonArray("uv");
                    used |= point(page,uv,0,16,write);
                    used |= point(page,uv,2,16,write);
                }
            }
        } else if (!obj.has("children") && !write) block(slots);
        if (obj.has("children")) for (var child : obj.getAsJsonObject("children").entrySet())
            used |= visit(child.getValue().getAsJsonObject(),slots,unsafe,write);
        return used;
    }
    // No blanket exemption for inherited models. Only a pure texture substitution
    // with both slots accounted for can reuse its parent's audited UV transform.
    private boolean pairedSkin(JsonObject child) throws IOException {
        String parent = text(child,"parent");
        if (!parent.matches("samidare:block/torii/torii_[a-z0-9_]+") || !pages.containsKey(GRANITE)
                || !Set.of("parent","textures","render_type","ambientocclusion").containsAll(child.keySet())
                || !skin(child,GRANITE)) return false;
        Path path = root.resolve(MODELS+parent.substring(9)+".json");
        if (!Files.isRegularFile(path)) return false;
        var source = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        return source.has("elements") && !source.has("parent") && !source.has("loader") && !source.has("children")
                && skin(source,VERMILION);
    }
    private static boolean skin(JsonObject obj, String id) {
        if (!obj.has("textures")) return false;
        var slots = obj.getAsJsonObject("textures");
        return slots.size()==2 && id.equals(text(slots,"particle")) && id.equals(text(slots,"body"));
    }
    void model(String file, boolean write) throws IOException {
        String name = "samidare:" + file.substring(MODELS.length(),file.length()-5);
        String raw = Files.readString(root.resolve(file));
        var obj = JsonParser.parseString(raw).getAsJsonObject();
        boolean unsafe = locked.contains(name) || inherited.contains(name);
        if (!write && !unsafe && name.startsWith("samidare:block/torii/") && pairedSkin(obj)) return;
        if (!visit(obj,Map.of(),unsafe,write)) return;
        if (!write) models.add(file);
        else {
            Files.writeString(output(file),gson.toJson(obj));
            changed.add(file.substring(MODELS.length()));
        }
    }
    // Urban polygons already store pixel coordinates. Never rebuild their vertex data;
    // validate both catalogues with a streaming reader, then change only the page divisor.
    void scanGeometry(String file) throws IOException {
        if (!Files.exists(root.resolve(file))) return;
        geometry.add(file);
        try (var in = new JsonReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(root.resolve(file))), UTF_8))) {
            in.beginObject();
            if (!in.nextName().equals("atlases")) throw new IOException("Unexpected geometry header");
            var entries = JsonParser.parseReader(in).getAsJsonArray();
            Page[] sheets = new Page[entries.size()];
            for (int i=0; i<entries.size(); i++) {
                var meta = entries.get(i).getAsJsonObject();
                String key = "samidare:" + text(meta,"resource");
                var page = pages.get(key);
                if (page == null) continue;
                if (!key.startsWith("samidare:block/urban_city/") && !key.equals("samidare:block/door/entrance_glazing")) {
                    page.blocked = true; continue;
                }
                String prev = urban.put(i,key);
                if (prev!=null && !key.equals(prev) || meta.get("width").getAsInt()!=page.size || meta.get("height").getAsInt()!=page.size)
                    throw new IOException("Inconsistent urban sheet: " + key);
                sheets[i] = page;
            }
            if (!in.nextName().equals("meshes")) throw new IOException("Unexpected mesh layout");
            in.beginArray();
            while (in.hasNext()) {
                in.beginArray();
                while (in.hasNext()) {
                    in.beginArray();
                    var page = sheets[in.nextInt()];
                    if (page == null) in.skipValue();
                    else {
                        in.beginArray();
                        while (in.hasNext()) {
                            in.beginArray(); in.skipValue(); in.skipValue(); in.skipValue();
                            page.sample(in.nextDouble(),in.nextDouble(),page.size);
                            in.endArray();
                        }
                        in.endArray();
                    }
                    in.endArray();
                }
                in.endArray();
            }
            in.endArray();
        }
    }
    void writeGeometry(String file) throws IOException {
        try (var in = new GZIPInputStream(Files.newInputStream(root.resolve(file)))) {
            byte[] start = in.readNBytes(65536);
            String header = new String(start,UTF_8);
            int cut = header.indexOf(",\"meshes\":");
            if (cut<0 || !header.startsWith("{\"atlases\":")) throw new IOException("Unexpected geometry header: "+file);
            var obj = JsonParser.parseString(header.substring(0,cut)+"}").getAsJsonObject();
            boolean changed = false;
            for (var entry : obj.getAsJsonArray("atlases")) {
                var meta = entry.getAsJsonObject();
                var page = pages.get("samidare:" + text(meta,"resource"));
                if (page==null || !page.active()) continue;
                meta.addProperty("height",page.height);
                changed = true;
            }
            if (!changed) return;
            try (var to = new GZIPOutputStream(Files.newOutputStream(output(file)))) {
                String json = gson.toJson(obj);
                to.write(json.substring(0,json.length()-1).getBytes(UTF_8));
                int pos = header.substring(0,cut).getBytes(UTF_8).length;
                to.write(start,pos,start.length-pos);
                in.transferTo(to);
            }
        }
    }
    void compile() throws IOException {
        if (Files.exists(root.resolve(MANIFEST))) throw new IOException("Already compacted");
        if (!Files.isDirectory(root.resolve(TEX+"block"))) throw new IOException("Missing Samidare textures");
        ImageIO.setUseCache(false);
        candidates();
        for (var file : files(ASSETS+"blockstates/", ".json")) {
            String json = Files.readString(root.resolve(file));
            if (json.contains("uvlock")) states(JsonParser.parseString(json));
        }
        for (var file : files(MODELS,".mtl")) {
            String mtl = Files.readString(root.resolve(file));
            pages.forEach((id,page) -> { if (mtl.contains(id)) page.blocked = true; });
        }
        scanGeometry(GEOMETRY+"geometry.json.gz");
        scanGeometry(GEOMETRY+"street_geometry.json.gz");
        for (var file : files(MODELS,".json")) model(file,false);
        // A parent shared with a different skin cannot change its UV in isolation.
        var seen = new HashSet<String>();
        while (!seen.containsAll(inherited)) for (var id : List.copyOf(inherited)) {
            if (!seen.add(id)) continue;
            String file = MODELS+id.substring(9)+".json";
            if (Files.exists(root.resolve(file))) model(file,false);
        }
        var heights = new TreeMap<String,int[]>();
        long saved = 0;
        for (var e : pages.entrySet()) {
            var page = e.getValue();
            if (!page.active()) continue;
            String key = e.getKey().substring(9), file = TEX+key+".png";
            var original = read(file);
            var image = original.getSubimage(0,0,page.size,page.height);
            try (var stream = Files.newOutputStream(output(file))) {
                if (!ImageIO.write(image,"png",stream)) throw new IOException("PNG encoder missing");
            }
            heights.put(key,new int[]{page.size,page.height});
            saved += (long)page.size*(page.size-page.height);
        }
        for (String file : models) model(file,true);
        for (String file : geometry) writeGeometry(file);
        Files.writeString(output(MANIFEST),gson.toJson(new TreeMap<>(Map.of("format",1,"heights",heights,"models",changed,"saved_pixels",saved)))+"\n");
        System.out.printf("SRA: %d sheets; %,d unused texels removed%n",heights.size(),saved);
    }
    public static void main(String[] args) throws IOException {
        if (args.length!=2) throw new IllegalArgumentException("Usage: SraAtlas <raw resources or jar> <empty overlay>");
        Path source=Path.of(args[0]), out=Path.of(args[1]);
        if (Files.exists(out)) try (var entries=Files.list(out)) {
            if (entries.findAny().isPresent()) throw new IOException("Use an empty output directory: "+out);
        }
        if (Files.isDirectory(source)) new SraAtlas(source,out).compile();
        else try (var zip=FileSystems.newFileSystem(source)) { new SraAtlas(zip.getPath("/"),out).compile(); }
    }
}
