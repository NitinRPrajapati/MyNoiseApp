# Play Console declarations

Answers for version 1.0, written on 27 December 2026. The wording in Play Console may differ slightly.
Review them, and `docs/privacy-policy.md`, before adding a server connection, accounts, comments,
public maps, ads, analytics or crash reporting.

## Data safety

Not needed while the app is only on internal testing; required from closed testing onwards.

Privacy policy: https://nitinrprajapati.github.io/MyNoiseApp/privacy-policy

| Question | Answer |
|---|---|
| Does the app collect or share any of the required user data types? | Yes |
| Is all user data encrypted in transit? | Yes (the map uses HTTPS) |
| Account creation methods | The app does not allow users to create an account |
| Can users request that their data is deleted? | No (the developer holds no user data) |

The only data type to tick is **Location > Approximate location**:

| Question | Answer |
|---|---|
| Collected, shared or both? | Both |
| Processed ephemerally? | No |
| Required, or can users choose? | Users can choose |
| Why is it collected? | App functionality |
| Why is it shared? | App functionality |

Reasons:

- The map requests tiles from OpenFreeMap, usually around the user. This is the only data the app sends
  off the phone by itself.
- Approximate, not precise: the most detailed tile (zoom 14) covers about 5 km² in Ahmedabad, and Google
  counts 3 km² or more as approximate. Exact GPS positions are not sent.
- Shared: OpenFreeMap's privacy policy says it is an independent controller and does not process data on
  behalf of apps, so Google's service provider exemption does not fit.
- Not ephemeral: OpenFreeMap's error logs may hold the IP address and requested URL for up to 7 days.
- Users can choose: the app measures without location permission.

Leave unticked:

| Data type | Why |
|---|---|
| Precise location | Exact positions stay on the phone |
| Audio | Sound is analysed on the phone and never saved or sent |
| Files and docs | Files leave only when the user shares them |
| Device or other IDs | The app does not read any |
| App activity, crash logs, diagnostics | No analytics or crash reporting |
| Personal info | No accounts or sign-up forms |

## Content rating

Category: **All Other App Types**

| Topic | Answer | Why |
|---|---|---|
| Violence, blood or frightening content | No | None in the app |
| Sexual content or nudity | No | None in the app |
| Offensive language | No | None in the app |
| Drugs, alcohol or tobacco | No | None in the app's own content |
| Promotes or sells age-restricted products | No | No ads or sales |
| Gambling, simulated gambling or cash rewards | No | None in the app |
| Users can interact or exchange content in the app | No | No accounts, chat or posts; exporting through Android's share menu is not this |
| Shares the user's location with other users | No | Positions stay on the phone unless the user exports a file |
| Digital purchases | No | Nothing to buy |
| Web browser or search engine | No | Links open in the phone's own browser |
| Mainly a news or educational product | No | It is a measuring tool |
| Features content that is not part of the initial download | Yes | Map images come from OpenFreeMap; answer No to follow-up questions about sensitive material |

## Health apps

Not needed while the app is only on internal testing; required from closed testing onwards.

Answer: **My app doesn't provide any health features**. This is true only while the app and its listing
contain no health information. WHO health effects were removed before the first release, because Google
may ask for an organisation account for health apps.
