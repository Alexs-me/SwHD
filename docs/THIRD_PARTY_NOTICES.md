# Third-party notices

## WAstatus Android self-host implementation

The SwCiputih self-host runtime integration adapts portions of the Android self-host
implementation and Node.js bot architecture from the supplied WAstatus project.

The adapted native runner, Android service lifecycle, and bundled bot implementation
are distributed under GNU GPL version 3. The corresponding license text is included
at `licenses/WAstatus-GPL-3.0.txt`. The bot's bundled npm dependencies have their
individual license texts generated into the APK asset
`THIRD_PARTY_LICENSES.txt` by `selfhost/build.mjs`.

The SwCiputih Compose UI, navigation, and media-processing screens remain separate
from the WAstatus UI.
