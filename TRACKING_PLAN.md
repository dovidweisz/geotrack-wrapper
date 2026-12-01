# Morning and afternoon ride tracking

Automatically log morning and afternoon rides for every route assigned to the signed-in GeoTrack parent account. Measure morning rides from the assigned pickup stop to school and afternoon rides from school to the assigned drop-off stop. Report how many minutes each ride exceeds the 45-minute benchmark.

## Verify the data source

Sign in to the parent portal on desktop Chrome and check the assigned route list and any trip history. Determine which route, trip, stop, and timestamp fields the account receives. If the necessary data is live only, verify it during a run in each direction. Use redacted fixtures for development and keep credentials, session tokens, and rider data out of the repository.

## Collect and record trips

- Refresh the account's assigned routes in both directions automatically. Match observations to the same route, trip, direction, stop, and service date so routes and repeat observations stay distinct.
- Prefer boarding and exit timestamps when available. If the portal provides stop arrival events, label them as bus arrivals. If only GPS is available, estimate each arrival from fresh observations near the assigned stops and label it as a GPS estimate. Preserve the source separately for each timestamp.
- Store morning stop pickup and school arrival, and afternoon school pickup and stop drop-off. Calculate elapsed ride time and time over 45 minutes for each trip. A 70-minute ride is 25 minutes over. Store the source timestamps and display them in the route's local time zone.
- Use trip history to recover missed observations when available. For live-only data, verify background collection on Android with the screen off. Flag expired sessions, gaps, and incomplete trips. Calculate a duration only when both endpoints belong to the same trip and are in order.
- Keep the history on the device and allow CSV export with dates, route labels, directions, timestamps, sources, durations, and status.

## Validate and release

Check simultaneous routes, duplicate observations, missing timestamps, and trips below, at, and above 45 minutes. Check that morning and afternoon trips on the same route and date produce separate records. Compare a real trip in each direction against the portal and verify the CSV. Sign the release with the original GeoTrack signing key and verify update compatibility with the existing APK when available.
