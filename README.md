# samsung-health-to-fit

Converts heart rate data from a non-GPS Samsung Health workout (`live_data.json`) into a `.fit` file. Single class, no dependencies. Output is compatible with Strava.

## Requirements
- Java 11+

## Usage
1. Put the JSON file in the classpath root (e.g. `src/main/resources/`).
2. Run JsonToFit.main
3. Find the output file with original name but ending .fit
   - you can upload this file to Strava.

## How to get workout data
1. In Samsung Health, open the menu (three lines), then Settings (gear icon), then **Download personal data**.
    - Each time you download it adds additional folder named `samsunghealth_<account>_<yyyyMMddHHmmss>`.
    - Each one is a separate download. The timestamp is when the export was made.
    - Every export is a full snapshot up to that moment, so pick the newest one.
2. Copy the downloaded folder to your computer. Easiest way: connect through USB > phone USB Settings > Transferring files
3. Open `com.samsung.shealth.exercise.<timestamp>.csv` (in Excel: Data > From Text/CSV; headers may be on row 2).
    - Find your workout by the `com.samsung.health.exercise.start_time` column.
    - On that row, copy the value from the `com.samsung.health.exercise.datauuid` column.
4. In the same export folder, go to `jsons\com.samsung.shealth.exercise\<first character of datauuid>\` and find `<datauuid>.com.samsung.health.exercise.live_data.json`.
5. Put that file in the classpath root (e.g. `src/main/resources/`) and run the converter.