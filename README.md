# LLC Formation Cost by State (Android)

The Android app of [LLCformation.cc](https://llcformation.cc): what a US LLC or C corporation costs to form and to keep in every state, what each formation service charges for the same company, and reminders for its state filing and Form 5472.

- Kotlin and Jetpack Compose, no account, no ads, no tracking.
- Compare formation services from the state totals. A bill shows the amount due at filing separately from the first year and later years. Open that plan on LLCformation.cc to check the price before ordering.
- Carries a full offline copy. Updates from `https://llcformation.cc/api/v1/formation-costs` are checked against the selected state, business type, owner choice and bill before replacing saved prices. Only public prices are cached. If the state changes its fees and no matching list is available, the app offers the same comparison on the website.
- State fees are read on each state's official website. The app names that website and the day it was read. LLCformation.cc is not a government agency and does not represent one.
- `refresh_data.py` copies the site's own data and logos into the app. Every push is tested and built by GitHub Actions.

## Look something up

| Question | Page |
| --- | --- |
| What does an LLC cost in each state? | https://llcformation.cc/states |
| How does a founder without an SSN get an EIN? | https://llcformation.cc/non-us-founders/ein-without-ssn |
| Who files Form 5472? | https://llcformation.cc/non-us-founders/form-5472 |
