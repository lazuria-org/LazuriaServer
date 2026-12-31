package lazuria.server;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;
import javax.net.ssl.HttpsURLConnection;

/** A download is always explicit, pinned, and staged outside the live installation. */
final class ModManifest {
    private static final String HEADER = "# lazuria-mods-v1\tsha256\tpath\toptional-https-url";
    private static final long LIMIT = 256L << 20;

    private ModManifest() {}

    static void create(ModCatalog catalog, Path output) throws IOException {
        Map<String, String> sources = new HashMap<>();
        Path file = catalog.root.resolve("mod-sources.tsv");
        if (ModCatalog.present(file)) {
            for (String line : ModCatalog.lines(file)) {
                if (line.startsWith("#") || line.trim().isEmpty()) continue;
                String[] pair = line.split("\t", -1);
                if (pair.length != 2 || sources.put(ModCatalog.validate(pair[0]), link(pair[1]).toString()) != null) {
                    throw new IOException("Expected unique archive paths and HTTPS URLs in mod-sources.tsv");
                }
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (String name : catalog.files) {
            if (ModCatalog.HOST_ONLY.equals(name)) continue;
            String source = sources.remove(name);
            lines.add(hash(catalog.root.resolve(name)) + "\t" + name + (source == null ? "" : "\t" + source));
        }
        if (!sources.isEmpty()) throw new IOException("Unmatched path in mod-sources.tsv");
        Files.write(output, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
    }

    static String hash(Path path) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (InputStream in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = new byte[65536];
            for (int n; (n = in.read(bytes)) >= 0;) digest.update(bytes, 0, n);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", b & 255));
        return hex.toString();
    }

    static void check(Path manifest, Path dir, Set<String> approved) throws IOException {
        List<String> rows = ModCatalog.lines(manifest);
        if (rows.isEmpty() || !HEADER.equals(rows.remove(0))) throw new IOException("Unknown manifest format");
        Set<String> seen = new HashSet<>();
        for (String row : rows) {
            String[] fields = row.split("\t", -1);
            if (fields.length < 2 || fields.length > 3 || !fields[0].matches("[0-9a-f]{64}")
                    || !seen.add(ModCatalog.validate(fields[1]).toLowerCase(Locale.ROOT))) {
                throw new IOException("Malformed or duplicate manifest entry");
            }
            if (fields.length == 3) {
                URL url = link(fields[2]);
                if (approved != null && !approved.contains(url.getHost().toLowerCase(Locale.ROOT))) {
                    throw new IOException("Unapproved download host " + url.getHost());
                }
            }
        }
        if (approved != null) {
            Files.createDirectory(dir);
            Files.createDirectory(dir.resolve("mods"));
            Files.createDirectory(dir.resolve("jarmods"));
        }
        int missing = 0;
        for (String row : rows) {
            String[] fields = row.split("\t", -1);
            Path target = dir.resolve(fields[1]);
            if (approved != null && fields.length == 3) download(link(fields[2]), target, fields[0]);
            if (!ModCatalog.present(target.getParent()) || !ModCatalog.present(target)) {
                System.out.println("Supply manually: " + fields[1]);
                missing++;
            } else {
                verify(target, fields[0]);
            }
        }
        if (missing != 0) throw new IOException(missing + " missing archives. Complete the folder and run verifymods.");
        System.out.println("Verified " + rows.size() + " listed client archives.");
    }

    private static void verify(Path target, String sha) throws IOException {
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) || !sha.equals(hash(target))) {
            throw new IOException("SHA-256 mismatch for " + target.getFileName());
        }
        try (ZipFile archive = new ZipFile(target.toFile())) {
            if (archive.size() == 0) throw new IOException("Empty archive: " + target);
        }
    }

    private static URL link(String address) throws IOException {
        try {
            URI uri = new URI(address);
            if ("https".equals(uri.getScheme()) && uri.getHost() != null && uri.getPort() == -1
                    && uri.getRawQuery() == null && uri.getRawFragment() == null && uri.getRawUserInfo() == null) {
                return uri.toURL();
            }
        } catch (URISyntaxException invalid) {
            // Do not echo a malformed address that may contain credentials.
        }
        throw new IOException("Use a direct HTTPS URL without credentials, ports, queries or fragments");
    }

    private static void download(URL url, Path target, String sha) throws IOException {
        HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        Path temp = Files.createTempFile(target.getParent(), "download-", ".part");
        try {
            if (conn.getResponseCode() != 200 || conn.getContentLengthLong() > LIMIT) {
                throw new IOException("Download refused for " + target.getFileName());
            }
            try (InputStream in = conn.getInputStream(); OutputStream out = Files.newOutputStream(temp)) {
                byte[] buffer = new byte[65536];
                long total = 0;
                for (int n; (n = in.read(buffer)) >= 0;) {
                    total += n;
                    if (total > LIMIT) throw new IOException("Archive exceeds 256 MiB");
                    out.write(buffer, 0, n);
                }
            }
            verify(temp, sha);
            Files.move(temp, target);
        } finally {
            conn.disconnect();
            Files.deleteIfExists(temp);
        }
    }
}
