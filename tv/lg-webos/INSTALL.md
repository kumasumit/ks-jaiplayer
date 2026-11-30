# Install KS JaiPlayer (Beta) on an LG TV

Beta: not yet tested on a real LG TV. For webOS TVs from 2020 (webOS 5) or newer.

An LG TV in Developer Mode installs the `.ipk` with LG's own free tools. On webOS the app cannot
open the TV's files or USB drives: it plays network links (http or https).

## You need

- A free LG developer account.
- A computer with Node.js and LG's command-line tools: `npm install -g @webos-tools/cli`.
- The TV and the computer on the same home network.

## Steps

1. On the TV, install **Developer Mode** from the LG Content Store, sign in, turn **Dev Mode
   Status** on (the TV restarts), then turn **Key Server** on.
2. Add the TV on your computer (the TV's IP address, port `9922`, user `prisoner`):

   ```sh
   ares-setup-device
   ```

3. Get the TV's key, typing the passphrase the Developer Mode app shows:

   ```sh
   ares-novacom --device TV_NAME --getkey
   ```

4. Install the downloaded file:

   ```sh
   ares-install --device TV_NAME ks-jaiplayer.ipk
   ```

A Developer Mode session lasts at most 1,000 hours. Press **EXTEND** in the Developer Mode app before
it runs out: when it expires, Developer Mode turns off, the installed apps are removed, and it cannot
be extended any more. Ten restarts without a network connection also end it. An `.apk` file does not
run on an LG TV.

To remove KS JaiPlayer: `ares-install --device TV_NAME --remove com.ks.jaiplayer`.
