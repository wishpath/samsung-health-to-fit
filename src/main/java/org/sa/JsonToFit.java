package org.sa;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class JsonToFit {
  private static final Path inputFolder = Path.of("src/main/resources/target_json_files");
  private static final Path outputFolder = Path.of("src/main/resources/output");

  public static void main(String[] args) throws Exception {
    Files.createDirectories(outputFolder);

    //run through all input json files and convert each
    try (DirectoryStream<Path> jsonFiles = Files.newDirectoryStream(inputFolder, "*.json")) {
      for (Path jsonFile : jsonFiles) {
        try {
          convert(jsonFile);
        } catch (Exception exception) {
          System.err.println("Failed: " + jsonFile.getFileName() + " - " + exception.getMessage());
        }
      }
    }
  }

  static void convert(Path jsonFile) throws Exception {
    FitContent fit = new FitContent();
    String json = Files.readString(jsonFile);

    // get heartrate samples from this json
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
    fit.defineMessage(0, 0, 0, 1, 0, 1, 2, 0x84, 2, 2, 0x84, 4, 4, 0x86);
    fit.write(0); fit.write(4, 1); fit.write(255, 2);
    fit.write(0, 2); fit.write(startTime, 4);

    // Heart rate records
    fit. defineMessage(1, 20, 253, 4, 0x86, 3, 1, 2);
    for (long[] sample : heartRateSamples) {
      fit.write(1); fit.write(sample[0], 4); fit.write(sample[1], 1);
    }

    // Session
    fit.defineMessage(2, 18, 253, 4, 0x86, 2, 4, 0x86, 7, 4, 0x86, 8, 4, 0x86, 5, 1, 0, 6, 1, 0, 16, 1, 2, 17, 1, 2, 0, 1, 0, 1, 1, 0);
    fit.write(2);
    fit.write(endTime, 4); fit.write(startTime, 4);
    fit.write(durationMs, 4); fit.write(durationMs, 4);
    fit.write(10, 1); fit.write(0, 1);
    fit.write(avgHeartRate, 1); fit.write(maxHeartRate, 1);
    fit.write(8, 1); fit.write(1, 1);

    // Activity
    fit.defineMessage(3, 34, 253, 4, 0x86, 0, 4, 0x86, 1, 2, 0x84, 2, 1, 0, 3, 1, 0, 4, 1, 0);
    fit.write(3); fit.write(endTime, 4); fit.write(durationMs, 4);
    fit.write(1, 2); fit.write(0, 1);
    fit.write(26, 1); fit.write(1, 1);

    // FIT header and checksum
    byte[] fitData = fit.toByteArray();
    fit.reset();
    fit.write(14); fit.write(0x20);
    fit.write(2100, 2); fit.write(fitData.length, 4);
    fit.write(".FIT".getBytes()); fit.write(0, 2);
    fit.write(fitData);

    int checksum = 0;
    for (byte value : fit.toByteArray()) checksum = fit.calculateCrc(checksum, value & 255);
    fit.write(checksum, 2);

    String outputName = jsonFile.getFileName().toString().replaceFirst("\\.json$", ".fit");
    Path outputFile = outputFolder.resolve(outputName);
    Files.write(outputFile, fit.toByteArray());

    System.out.println(heartRateSamples.size() + " samples -> " + outputFile);
  }
}