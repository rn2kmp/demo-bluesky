# Bluesky post detail in Kotlin Multiplatform

The Android post detail route now opens a Kotlin/Compose Multiplatform screen by default. The original React Native screen is still available on the same route through **Thread options → Use classic post view**. In the classic screen, choose **Thread options → Use Compose post view** to switch back.

## What changed

The shared Compose module in [`kmp/shared`](../kmp/shared) renders the thread, reply layouts, post controls, menus, and media. RN2KMP exposes it through the generic [`react-native-bluesky-kmp`](../packages/react-native-bluesky-kmp) package so future screens can use the same integration. The existing React Native route continues to own navigation, data fetching, and post mutations. Both renderers use the same thread data and settings.

## Pixel 7a comparisons

Each screenshot shows the same thread on the same Pixel 7a. **React Native is on the left. Compose is on the right.**

### Text thread

![Text thread on the Pixel 7a with React Native on the left and Compose on the right](./text-thread.png)

### Image thread

![Image thread on the Pixel 7a with React Native on the left and Compose on the right](./image-thread.png)

## Result

On the Pixel 7a, we verified switching renderers in both directions, changing the reply layout, opening the reply composer, canceling a hide-reply confirmation, viewing image alt text, and playing a video. The Android build, type checks, lint, formatting, and 31 targeted route and thread-cache tests passed.

Full parity is still incomplete. The screenshot crops differ by about 2.0% of pixels for the text thread and 4.8% for the image thread. Visible differences include text wrapping, spacing, and some controls. The composer, reporting, chat, and interaction settings still open their existing React Native flows. Some badge, moderation, and video-control variants also differ. iOS device testing is pending.
