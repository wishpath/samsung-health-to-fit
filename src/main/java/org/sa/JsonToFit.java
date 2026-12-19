package org.sa;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class JsonToFit {
  static ByteArrayOutputStream output = new ByteArrayOutputStream();

  static void writeLittleEndian(long value, int bytes) {
    for (int index = 0; index < bytes; index++) output.write((int) (value >> (8 * index)) & 255);
  }

  static void defineMessage(int localType, int globalType, int... fields) {
    output.write(0x40 | localType);
    output.write(0); output.write(0);
    writeLittleEndian(globalType, 2);
    output.write(fields.length / 3);
    for (int field : fields) output.write(field);
  }

  static int calculateCrc(int crc, int value) {
    int[] table = {0, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401, 0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400};
    crc = ((crc >> 4) & 0x0FFF) ^ table[crc & 15] ^ table[value & 15];
    return ((crc >> 4) & 0x0FFF) ^ table[crc & 15] ^ table[(value >> 4) & 15];
  }

  public static void main(String[] args) throws Exception {
    Path inputFolder = Path.of("src/main/resources/target_json_files");
    Path outputFolder = Path.of("src/main/resources/output");
    Files.createDirectories(outputFolder);

    try (DirectoryStream<Path> jsonFiles = Files.newDirectoryStream(inputFolder, "*.json")) {
      for (Path jsonFile : jsonFiles) {
        try {
          convert(jsonFile, outputFolder);
        } catch (Exception exception) {
          System.err.println("Failed: " + jsonFile.getFileName() + " - " + exception.getMessage());
        }
      }
    }
  }

  static void convert(Path jsonFile, Path outputFolder) throws Exception {
    output.reset();
    String json = Files.readString(jsonFile);
    List<long[]> heartRateSamples = new ArrayList<>();

    Pattern timestampPattern = Pattern.compile("\"start_time\"\\s*:\\s*(\\d+)");
    Pattern heartRatePattern = Pattern.compile("\"heart_rate\"\\s*:\\s*([\\d.]+)");
    Matcher jsonObjects = Pattern.compile("\\{[^{}]*\\}").matcher(json);

    while (jsonObjects.find()) {
      Matcher timestamp = timestampPattern.matcher(jsonObjects.group());
      Matcher heartRate = heartRatePattern.matcher(jsonObjects.group());

      if (timestamp.find() && heartRate.find() && Double.parseDouble(heartRate.group(1)) > 0) {
        long unixTimestamp = Long.parseLong(timestamp.group(1));
        long fitTimestamp = (unixTimestamp > 1e11 ? unixTimestamp / 1000 : unixTimestamp) - 631065600L;
        heartRateSamples.add(new long[]{fitTimestamp, Math.round(Double.parseDouble(heartRate.group(1)))});
      }
    }

    if (heartRateSamples.isEmpty()) {
      System.out.println("Skipped (no heart rate): " + jsonFile.getFileName());
      return;
    }

    heartRateSamples.sort(Comparator.comparingLong(sample -> sample[0]));

    long startTime = heartRateSamples.get(0)[0];
    long endTime = heartRateSamples.get(heartRateSamples.size() - 1)[0];
    long durationMs = (endTime - startTime) * 1000;
    long maxHeartRate = heartRateSamples.stream().mapToLong(sample -> sample[1]).max().getAsLong();
    long avgHeartRate = Math.round(heartRateSamples.stream().mapToLong(sample -> sample[1]).average().getAsDouble());

    // File ID
    defineMessage(0, 0, 0, 1, 0, 1, 2, 0x84, 2, 2, 0x84, 4, 4, 0x86);
    output.write(0); writeLittleEndian(4, 1); writeLittleEndian(255, 2);
    writeLittleEndian(0, 2); writeLittleEndian(startTime, 4);

    // Heart rate records
    defineMessage(1, 20, 253, 4, 0x86, 3, 1, 2);
    for (long[] sample : heartRateSamples) {
      output.write(1); writeLittleEndian(sample[0], 4); writeLittleEndian(sample[1], 1);
    }

    // Session
    defineMessage(2, 18, 253, 4, 0x86, 2, 4, 0x86, 7, 4, 0x86, 8, 4, 0x86, 5, 1, 0, 6, 1, 0, 16, 1, 2, 17, 1, 2, 0, 1, 0, 1, 1, 0);
    output.write(2);
    writeLittleEndian(endTime, 4); writeLittleEndian(startTime, 4);
    writeLittleEndian(durationMs, 4); writeLittleEndian(durationMs, 4);
    writeLittleEndian(10, 1); writeLittleEndian(0, 1);
    writeLittleEndian(avgHeartRate, 1); writeLittleEndian(maxHeartRate, 1);
    writeLittleEndian(8, 1); writeLittleEndian(1, 1);

    // Activity
    defineMessage(3, 34, 253, 4, 0x86, 0, 4, 0x86, 1, 2, 0x84, 2, 1, 0, 3, 1, 0, 4, 1, 0);
    output.write(3); writeLittleEndian(endTime, 4); writeLittleEndian(durationMs, 4);
    writeLittleEndian(1, 2); writeLittleEndian(0, 1);
    writeLittleEndian(26, 1); writeLittleEndian(1, 1);

    // FIT header and checksum
    byte[] fitData = output.toByteArray();
    output.reset();
    output.write(14); output.write(0x20);
    writeLittleEndian(2100, 2); writeLittleEndian(fitData.length, 4);
    output.write(".FIT".getBytes()); writeLittleEndian(0, 2);
    output.write(fitData);

    int checksum = 0;
    for (byte value : output.toByteArray()) checksum = calculateCrc(checksum, value & 255);
    writeLittleEndian(checksum, 2);

    String outputName = jsonFile.getFileName().toString().replaceFirst("\\.json$", ".fit");
    Path outputFile = outputFolder.resolve(outputName);
    Files.write(outputFile, output.toByteArray());

    System.out.println(heartRateSamples.size() + " samples -> " + outputFile);
  }
}