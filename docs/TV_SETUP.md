# Putting the game on the TV

The game never mirrors the phone. The TV shows its own full-screen picture and the phone becomes the remote.
There are three ways to connect, and all use the same page (the `tv/` folder).

## 1. Google TV or Android TV: nothing to register

The same app file runs on the TV. Install it there as well as on the phone, then either:

- **Phone as the remote:** open the app on the TV. On the phone, tap **Play on the TV** and pick your TV.
  Press Back on the TV remote to disconnect. Both need the same Wi-Fi, and guest networks usually block this.
- **TV on its own:** play with the arrows and OK on the TV remote. No phone needed.

The phone talks straight to the TV over the home Wi-Fi (`tv/WifiLink.kt`). Nothing goes over the internet.

If the phone cannot see the TV:

- The game must be open on its first screen on the TV, and version 1.3 or later must be on both.
- The TV's first screen shows a number such as `192.168.1.23`. After a few seconds the phone offers a box to type it in.
- The phone shows its own number there too. If the first three parts differ, the two are on different networks: check for a
  guest network, or a mesh or extender with its own name.
- On Android 17 the phone asks to use the local network. If that was refused, the sheet has a button to the app's settings.

The phone looks in two ways at once: it listens for TVs announcing themselves (mDNS, which some routers swallow), and it asks
every address on the home network on ports 47611 and 47612.
Older Chromecasts that came without a remote can't install apps; use 2 or 3 for those.

## 2. Cable or wireless display

Nothing to set up. Plug in a USB-C to HDMI adapter, or connect a wireless display from the phone's
display settings, then open the app. The TV picture appears by itself. The page is built into the app, so it needs no internet.

Not every phone can send a picture over USB-C. Check that yours supports "DisplayPort over USB-C" or wireless display.

## 3. Casting without installing anything on the TV: one-off setup

Google only lets a Chromecast open a page that its developer has registered. Until that is done, the app hides the
Chromecast button. The registration has to be in your own name, so these steps can't be done for you.

1. **Host the `tv/` folder** on any HTTPS web space, for example Firebase Hosting, Netlify, GitHub Pages or your own site.
   Upload the whole folder and check that `https://your-address/index.html` shows the SuperSant lobby in a browser.
2. **Register as a Cast developer** at <https://cast.google.com/publish>. Google charges a small one-time fee.
3. Choose **Add new application**, then **Custom receiver**. Enter the address from step 1. You get an **application ID** of 8 characters.
4. While testing, add your Chromecast under **Cast receiver devices** using its serial number, wait about 15 minutes and restart it.
5. Put the ID in `gradle.properties`:

   ```
   cast.appId=ABCD1234
   ```

   Build again. **Play on the TV** on the home screen now offers **Find my Chromecast**.
6. When you're happy, press **Publish** in the Cast console so it works on every family's TV, not only yours.

### If the TV isn't found

- The phone and the TV must be on the same Wi-Fi. Guest networks usually block this.
- Android 17 asks for permission to find devices on the local network the first time. Allow it, or turn it on later in the app's settings.
- An unpublished application only runs on the test devices from step 4.

### If you change the TV page

Upload `tv/` again. If `tv/phulkari.js` changes, change `app/src/main/java/com/supersantsikhi/app/art/Phulkari.kt` to match.
`node tools/check_tv.js` tells you if the two ever differ.
