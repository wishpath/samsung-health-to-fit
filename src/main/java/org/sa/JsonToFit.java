package org.sa;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class JsonToFit {
  static ByteArrayOutputStream o = new ByteArrayOutputStream();

  static void le(long v, int n) { for (int i = 0; i < n; i++) o.write((int) (v >> 8 * i) & 255); }

  // definition message: f = (field number, size, base type) triples
  static void def(int local, int global, int... f) {
    o.write(0x40 | local); o.write(0); o.write(0); le(global, 2); o.write(f.length / 3);
    for (int x : f) o.write(x);
  }

  static int crc(int c, int b) {
    int[] t = {0, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401, 0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400};
    c = ((c >> 4) & 0x0FFF) ^ t[c & 15] ^ t[b & 15];
    return ((c >> 4) & 0x0FFF) ^ t[c & 15] ^ t[(b >> 4) & 15];
  }

  public static void main(String[] a) throws Exception {
    String name = a.length > 0 ? a[0] : "b27f0a0d-4f40-44bc-8fb0-0c4ed3cadd1b.com.samsung.health.exercise.live_data.json";
    String json = new String(JsonToFit.class.getResourceAsStream("/" + name).readAllBytes());

    List<long[]> r = new ArrayList<>(); // {fit timestamp, heart rate}
    Pattern pt = Pattern.compile("\"start_time\"\\s*:\\s*(\\d+)"), ph = Pattern.compile("\"heart_rate\"\\s*:\\s*([\\d.]+)");
    Matcher m = Pattern.compile("\\{[^{}]*\\}").matcher(json);
    while (m.find()) {
      Matcher t = pt.matcher(m.group()), h = ph.matcher(m.group());
      if (t.find() && h.find() && Double.parseDouble(h.group(1)) > 0) {
        long ts = Long.parseLong(t.group(1));
        r.add(new long[]{(ts > 1e11 ? ts / 1000 : ts) - 631065600L, Math.round(Double.parseDouble(h.group(1)))});
      }
    }
    r.sort(Comparator.comparingLong(x -> x[0]));
    long t0 = r.get(0)[0], t1 = r.get(r.size() - 1)[0], ms = (t1 - t0) * 1000;
    long max = r.stream().mapToLong(x -> x[1]).max().getAsLong(), avg = Math.round(r.stream().mapToLong(x -> x[1]).average().getAsDouble());

    // file_id
    def(0, 0, 0, 1, 0, 1, 2, 0x84, 2, 2, 0x84, 4, 4, 0x86);
    o.write(0); le(4, 1); le(255, 2); le(0, 2); le(t0, 4);
    // records
    def(1, 20, 253, 4, 0x86, 3, 1, 2);
    for (long[] x : r) { o.write(1); le(x[0], 4); le(x[1], 1); }
    // session
    def(2, 18, 253, 4, 0x86, 2, 4, 0x86, 7, 4, 0x86, 8, 4, 0x86, 5, 1, 0, 6, 1, 0, 16, 1, 2, 17, 1, 2, 0, 1, 0, 1, 1, 0);
    o.write(2); le(t1, 4); le(t0, 4); le(ms, 4); le(ms, 4); le(10, 1); le(0, 1); le(avg, 1); le(max, 1); le(8, 1); le(1, 1);
    // activity
    def(3, 34, 253, 4, 0x86, 0, 4, 0x86, 1, 2, 0x84, 2, 1, 0, 3, 1, 0, 4, 1, 0);
    o.write(3); le(t1, 4); le(ms, 4); le(1, 2); le(0, 1); le(26, 1); le(1, 1);

    byte[] d = o.toByteArray();
    o.reset();
    o.write(14); o.write(0x20); le(2100, 2); le(d.length, 4); o.write(".FIT".getBytes()); le(0, 2);
    o.write(d);
    int c = 0;
    for (byte b : o.toByteArray()) c = crc(c, b & 255);
    le(c, 2);

    Path out = Path.of(name.replace(".json", ".fit"));
    Files.write(out, o.toByteArray());
    System.out.println(r.size() + " samples -> " + out.toAbsolutePath());
  }
}