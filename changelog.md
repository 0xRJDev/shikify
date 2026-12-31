# Version 1.1.5-dev.7

Boost for Reddit:
- Switched dragging across bottom bar tabs from Android's drag-and-drop to plain touch with see-through tab launches, fixing lag while videos play and eliminating black flashes when dragging to or from Home. Thanks to @hxreborn.
- Added a Change screen while dragging setting in Shikify Settings → Glass & appearance (on by default); when off, the tab opens on release. Thanks to @hxreborn.
- Fixed Search, Inbox, and Profile lists redoing their layout nonstop alongside Patcheddit by using an ItemDecoration for bottom clearance. Thanks to @hxreborn.
- Fixed Home repeatedly requesting layouts while idle by guarding `setClipToPadding(false)` and `setClipChildren(false)` in `HeaderGradient`.

# Version 1.1.5-dev.6

Boost for Reddit:
- Added a Native backdrop blur toggle in Shikify Settings → Glass & appearance (shown on Android 17 QPR2+ and off by default) so you can switch between the new backdrop blur and the standard RenderNode blur.
- Reduced the native header blur from 4 stacked full-resolution passes to 1 pass to avoid heavy GPU load.

# Version 1.1.5-dev.5

Boost for Reddit:
- Added a Multireddits at bottom option in Shikify Settings → Glass & appearance to list multireddits after subreddits in Material search and the subscriptions sidebar.
- Glass surfaces and the fading top header blur now use Android's native `RenderNode.setBackdropRenderEffect` when available (Android 17 QPR2+), with automatic fallback on earlier builds.
- The comments `+` button no longer shows an inner shadow ring, expands smoothly into a single tall frosted glass bubble with synced submenu icons, and closes when you tap outside or scroll.
- The comment reply formatting bar floats as a rounded pill bubble above the gesture bar and rises above the keyboard when open.
- Inbox and Profile floating action buttons use circular frosted glass matching the bottom bar.
- Navigation drawer rows sit inset inside their rounded cards, and Search, Inbox, and Profile lists leave room to scroll past the floating bottom bar.

# Version 1.1.5-dev.4

Boost for Reddit:
- Fixed swipe actions on posts and comments doing nothing on Boost 1.14.5.
- Fixed holding a post or comment image to preview it on Boost 1.14.5.
- Swipe actions show a rounded tile beside the card instead of a flat bar. It stays a quiet neutral tile until you reach an action, then fades to that action's colour as its icon pops in. Letting go slides the card back instead of snapping.

# Version 1.1.5-dev.3

Boost for Reddit:
- Fixed Material search showing Boost's list of active subreddits instead of your feeds and subscriptions on Boost 1.14.5.

# Version 1.1.5-dev.2

Boost for Reddit:
- Now patches Boost 1.14.5. Patch it from the official 1.14.5 APK, and use Patcheddit 2.7.0 or later alongside Shikify.
- Parallel feed loading leaves Boost's own task start in place, so Patcheddit 2.7.0's faster History loading applies alongside it in either order.
- New Sliding tabs patch: switching tabs from the bottom bar slides the page sideways while the bar stays put. Press and drag along the bar to move a glass lens over the tabs: each tab opens as the lens passes over it, and you can keep dragging until you let go. The slide and the dragging each have their own switch in Shikify Settings → Glass & appearance.
- The single comment thread card has proper All comments and Full context buttons. They show when they are loading, and Full context is hidden on replies to the post, where there is nothing above to show.

# Version 1.1.5-dev.1

X (beta):
- New Material 3 for X (beta) patch for X 12.19.1-release.0, used alongside Piko 3.11.1: posts and threads on rounded cards, a floating glass bottom bar and reply pill, pill tabs, a blurred post header and an M3 post button, coloured from your wallpaper. It's a beta, so expect rough edges.

# Version 1.1.4

Boost for Reddit:
- Hold Share… in a post or comment menu to copy the link to it.
- Hold a post's share button to copy its link.
- New Share button option adds a share button to comments: tap to share the comment's link, hold to copy it.
- New Glass menus option makes post and comment menus a frosted bubble instead of blurring the whole screen.

# Version 1.1.4-dev.1

Boost for Reddit:
- Hold Share… in a post or comment menu to copy the link to it.
- Hold a post's share button to copy its link.
- New Share button option adds a share button to comments: tap to share the comment's link, hold to copy it.
- New Glass menus option makes post and comment menus a frosted bubble instead of blurring the whole screen.

# Version 1.1.3

Boost for Reddit:
- Fixed Boost crashing on a user's Overview and Comments tabs when patched together with Patcheddit 2.2.0's undelete.

# Version 1.1.2

Boost for Reddit:
- Now patches Boost 1.14.4. Patch it from the official 1.14.4 APK, and use Patcheddit 2.2.0 or later alongside Shikify.
- New Material 3 search page: Feeds, Subscriptions and results sit in rounded sections under a glass search bar.
- New Blurred header option blurs what scrolls under the top bar and fades out just below it, without a visible edge.
- New Glass header buttons option puts each top bar icon in a frosted glass circle.
- New Subscriptions button option hides the bottom bar's Subscriptions button, and the bar shrinks to fit the other four.
- New Subreddit colours option turns off the community colour tint on the top bar.
- Post flairs sit on their own line under the post details, after any NSFW or spoiler tag, in each community's own colours. Turn off Reddit flair colours for Material You colours instead.
- Inbox and profile tabs stand out from the cards, with the selected tab in a filled pill. Unread messages sit on a tinted card.
- Page loading and the remaining circular loaders use the expressive Material shape animation. While more posts load, it sits at the bottom of the screen.
- Swiping a post to vote or reply also works when you start on its image.
- Glass surfaces use a lighter frost, so they look like clear glass over dark posts.
- Galleries with more than one image run under the status bar like single images.
- Shikify Settings uses Material 3 switches, and changing a Loading setting offers to restart Boost straight away.
- Patches are grouped under Appearance, Comments, Media, Navigation and Performance in Morphe Manager.
- Smoother scrolling: Shikify's switches are read from memory instead of storage on every frame.
- The avatar on the bottom bar's profile button is left to Boost, which shows it itself from 1.14.4. Home account avatar still shows it beside Home and community icons beside their titles.
- Fixed the feed crashing when patched together with Patcheddit.
- Fixed videos playing on after leaving the video viewer.
- Fixed a gallery going black when reopened straight after closing it.
- Fixed the refresh circle sometimes staying stuck near the status bar.
- Fixed moving your finger during a hold-to-preview scrolling the list.
- Fixed the bottom navigation bar flickering between tabs and taking extra space for the system bar.

# Version 1.1.2-dev.9

Boost for Reddit:
- Now patches Boost 1.14.4. Patch it from the official 1.14.4 APK, and use Patcheddit 2.2.0 or later alongside Shikify.
- The avatar on the bottom bar's profile button is left to Boost, which shows it itself from 1.14.4. Home account avatar still shows it beside Home and community icons beside their titles.
- Galleries with more than one image run under the status bar like single images, instead of stopping below a black bar.
- The blurred header reaches a little below the top bar and fades out there, so the whole bar stays frosted without a visible line where the blur stops.
- Smoother scrolling: Shikify's switches are read from memory instead of storage on every frame.

# Version 1.1.2-dev.8

Boost for Reddit:
- Fixed the feed crashing when patched together with Patcheddit 2.1.0.
- The end of the feed leaves room for the loading indicator, so it no longer covers the last post.
- Post flairs sit on their own line under the subreddit, user and time, instead of in front of them, after any NSFW or spoiler tag.
- Moving your finger while holding an image to preview it no longer scrolls the list or closes the preview. It closes when you let go.
- The search page is Material 3: Feeds, Subscriptions and results sit in rounded sections, results scroll under a blurred header, the search bar is glass, and the back and filter buttons get glass circles when Glass header buttons is on.
- New Subscriptions button option in Shikify Settings hides the bottom bar's Subscriptions button, and the bar shrinks to fit the other four. The side panel still lists your subscriptions.
- Post flairs use each community's own colours again. Turn off Reddit flair colours in Shikify Settings for the Material You colours instead.
- Inbox and profile tabs stand out from the cards below, with the selected tab in a filled pill. Inbox cards show the message type in the accent colour, and unread messages sit on a tinted card.

# Version 1.1.2-dev.7

Boost for Reddit:
- While more posts load as you scroll, the loading indicator sits at the bottom of the screen instead of the middle.

# Version 1.1.2-dev.6

Boost for Reddit:
- The floating bottom navigation bar keeps to its own height instead of adding extra space for the system bar.
- Page loading and the remaining circular loaders (subreddit search, albums, video buffering and progress dialogs) use the expressive Material shape animation.
- Glass header buttons stay round on every screen, and the three-dot menu icon sits in the middle of its circle.

# Version 1.1.2-dev.5

Boost for Reddit:
- Swiping a post to vote or reply now also works when you start on its image.
- New Blurred header option in Shikify Settings blurs what scrolls under the top bar, easing off towards its bottom edge.
- New Glass header buttons option puts each top bar icon in a frosted glass circle.
- Glass surfaces use a lighter frost, so they look like clear glass over dark posts.
- The top bar shade now stops at the side menu's edge and dims with the rest of the screen, instead of disappearing.
- Posts and comments behind an open side menu can no longer be swiped.
- New Subreddit colours option turns off the community colour tint on the top bar. The tint is always off with Blurred header.

# Version 1.1.2-dev.4

Boost for Reddit:
- Flair text now sits in the middle of its pill instead of near the bottom.
- Shikify Settings uses Material 3 switches.
- Changing a Loading setting offers to restart Boost so it applies straight away.

# Version 1.1.2-dev.3

Boost for Reddit:
- Videos stop playing as soon as you leave the video viewer, by Back or by swiping.
- Glass sliders dim when glass effects are off.
- The bottom navigation bar no longer flickers between tabs.

# Version 1.1.2-dev.2

Boost for Reddit:
- Patches are now grouped under Appearance, Comments, Media, Navigation and Performance headers in Morphe Manager.

# Version 1.1.2-dev.1

Boost for Reddit:
- Fixed the refresh circle sometimes staying stuck near the status bar.
- Fixed a gallery going black when reopened straight after closing it.

# Version 1.1.1

Boost for Reddit:
- Renamed two patches to Material You and Material search. If they show as unselected in Morphe Manager, select them again.

# Version 1.1.0

Boost for Reddit:
- Split "Material You" into smaller patches, for 25 in total. Pick only what you want in Morphe Manager.
- New patches: HTTP/2 Reddit connection, Parallel content loading, Remove startup request queue, Instant saved login, Smaller first page, Improved online check, Material notices, Material dialogs, Inline flairs, Material search and Sliding screen transitions.
- New Loading page in Shikify Settings, and more switches under Glass & appearance. Switches only appear for patches you selected.

# Version 1.0.0

First public release, for Boost for Reddit 1.14.3.

Boost for Reddit:
- Material You colours across surfaces, the side panel, settings, dialogs and empty screens.
- Material search page, comments header, compact metadata and rounded thread groups.
- Swipe actions, hold to peek at media, predictive back and glass floating pills.
- Optional "Use system font" patch.
- Faster loading: no one-second request queue at launch, saved logins reused, parallel feeds and comments, and HTTP/2.
- Applies alongside Patcheddit 2.1.0-dev.4 in either order.
