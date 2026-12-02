# Bluesky post detail in Kotlin Multiplatform

The Android and iOS post detail routes open a shared Kotlin/Compose Multiplatform screen by default. The original React Native screen is still available on the same route through **Thread options → Use classic post view**. In the classic screen, choose **Thread options → Use Compose post view** to switch back.

## What changed

The shared Compose module renders the focused post, replies in linear or threaded layouts, post controls, menus, and media. Both platforms use the same Kotlin UI, with platform-specific video playback. RN2KMP exports the screen and its typed props and actions through a generic package that can host future screen migrations. [Shared Kotlin module](../kmp/shared) · [Generated bridge](../packages/react-native-bluesky-kmp)

The existing React Native route owns the thread query, navigation, and post mutations. It sends thread data, theme tokens, and settings to Compose and handles actions emitted by the screen. Both renderers use the same query and settings, so the switch compares the same post without changing routes.

On iOS, Expo autolinks the generated bridge pod. The app supplies the local path to the `shared` podspec because the pnpm `link:` install does not expose the bridge's nested Kotlin package to Expo autolinking. [Build setup](../docs/build.md#native-compose-screens)

## Device comparisons

Each pair shows the same thread on the same device. **React Native is on the left. Compose is on the right.**

### Android · Pixel 7a

**Text thread**

![Text thread on the Pixel 7a with React Native on the left and Compose on the right](./android-text-thread.png)

**Image thread**

![Image thread on the Pixel 7a with React Native on the left and Compose on the right](./android-image-thread.png)

### iOS · iPhone 11

**Text thread**

![Text thread on the iPhone 11 with React Native on the left and Compose on the right](./ios-text-thread.png)

**Image thread**

![Image thread on the iPhone 11 with React Native on the left and Compose on the right](./ios-image-thread.png)

## Result

On the Pixel 7a, we verified switching renderers in both directions, changing the reply layout, opening the reply composer, canceling a hide-reply confirmation, viewing image alt text, and playing a video.

On the iPhone 11, we installed and launched a separately signed development build, opened both posts through deep links, switched renderers in both directions, viewed image alt text in the Compose gallery, opened and canceled the reply composer, and played a video. The test build used a separate bundle identifier and excluded the app extensions from its signed copy.

The Android and iOS device builds, type checks, lint, formatting, and 31 targeted route and thread-cache tests passed.

Both iOS renderers center the header title. The Compose title’s horizontal center matches the classic title within one pixel on the iPhone 11.

Full parity is still incomplete. The Android screenshot crops differ by about 2.0% of pixels for the text thread and 4.8% for the image thread. The iOS crops differ by about 3.6% and 7.1%, respectively. Visible differences include text wrapping, spacing, controls, and the Bluesky badge beside the author. The composer, reporting, chat, and interaction settings still open their existing React Native flows. Some moderation and video-control variants also differ.
