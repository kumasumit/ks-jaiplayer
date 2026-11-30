# Install KS JaiPlayer (Beta) on a Samsung TV

Beta: not yet tested on a real Samsung TV. For TVs from 2020 (Tizen 5.5) or newer. An `.apk` file does not run on a Samsung
TV, and a `.wgt` cannot be installed from a USB stick.

A Samsung TV installs an app from outside the store only when it is signed with a certificate that
lists that TV. So you sign the downloaded `.wgt` with **your own** free Samsung certificate. The
certificate and your TV's ID stay on your computer: never send them to anyone, this project included.

## You need

- A computer with [Tizen Studio](https://developer.samsung.com/smarttv/develop/getting-started/setting-up-sdk/installing-tv-sdk.html).
  In its Package Manager add **TV Extensions** and **Samsung Certificate Extension**. Samsung's TV
  tools do not yet fully support Macs with Apple silicon; use a Windows, Linux or Intel Mac computer.
- A free Samsung account.
- The TV and the computer on the same home network.

## Steps

1. **Developer Mode on the TV:** open **Apps**, type `12345` with the remote's number keys, turn
   Developer Mode **On**, enter your computer's IP address, then restart the TV (hold the power
   button until it turns off, then turn it on).
2. **Connect:** in Tizen Studio open **Device Manager**, add the TV by its IP address and switch the
   connection on. Note the name shown for the TV.
3. **Certificate:** open **Certificate Manager**, add a profile, choose **Samsung**, then **TV**.
   Create an author certificate and a distributor certificate (sign in to your Samsung account).
   The connected TV's ID is added to the distributor certificate. Back up the author certificate:
   an update must be signed with the same one.
4. If Device Manager offers **Permit to install applications** for the TV (right-click it), choose it.
5. **Sign:** unzip the downloaded `.wgt` into an empty folder, then run, with your profile's name:

   ```sh
   tizen package -t wgt -s YOUR_PROFILE -- path/to/the-folder
   ```

6. **Install**, with the TV's name from step 2:

   ```sh
   tizen install -n "KS JaiPlayer.wgt" -t TV_NAME -- path/to/the-folder
   ```

KS JaiPlayer is now in the TV's apps. To remove it, delete it there like any other app.
