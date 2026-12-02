import {useCallback, useContext, useMemo, useRef, useState} from 'react'
import {type ColorValue, processColor, useWindowDimensions} from 'react-native'
import {
  PostThreadContent,
  type ThreadAction,
  type ThreadRow,
} from 'react-native-bluesky-kmp'
import Animated, {useAnimatedStyle} from 'react-native-reanimated'
import {AtUri} from '@atproto/syntax'
import {sanitizeUrl} from '@braintree/sanitize-url'
import {moderateProfile} from '@bsky/sdk/moderation'
import {plural} from '@lingui/core/macro'
import {useLingui} from '@lingui/react/macro'
import {useFocusEffect, useNavigation} from '@react-navigation/native'

import {useCleanError} from '#/lib/hooks/useCleanError'
import {useHideBottomBarBorderSetter} from '#/lib/hooks/useHideBottomBarBorder'
import {useGroupChatJoinIntent} from '#/lib/hooks/useIntentHandler'
import {useOpenLink} from '#/lib/hooks/useOpenLink'
import {useGetTimeAgo} from '#/lib/hooks/useTimeAgo'
import {getNavigationActionFromPath} from '#/lib/routes/linking'
import {makeListLink, makeProfileLink} from '#/lib/routes/links'
import {getHomeNavigationAction} from '#/lib/routes/navigation'
import {type NavigationProp} from '#/lib/routes/types'
import {sanitizeDisplayName} from '#/lib/strings/display-names'
import {sanitizeHandle} from '#/lib/strings/handles'
import {niceDate} from '#/lib/strings/time'
import {
  convertBskyAppUrlIfNeeded,
  getChatInviteCodeFromUrl,
  linkRequiresWarning,
} from '#/lib/strings/url-helpers'
import {Context as TranslationContext} from '#/lib/translation/context'
import {getPostLanguageTags, isPostInLanguage} from '#/locale/helpers'
import {usePostShadows} from '#/state/cache/post-shadow'
import {useLanguagePrefs} from '#/state/preferences'
import {useModerationOpts} from '#/state/preferences/moderation-opts'
import {useProfileQuery} from '#/state/queries/profile'
import {threadgateViewToAllowUISetting} from '#/state/queries/threadgate/util'
import {type ThreadItem} from '#/state/queries/usePostThread'
import {useSession} from '#/state/session'
import {useTickEveryMinute} from '#/state/shell'
import {useShellLayout} from '#/state/shell/shell-layout'
import {atoms as a, useAlf, useTheme} from '#/alf'
import {useGlobalDialogsControlContext} from '#/components/dialogs/Context'
import {type PostMenuConfirmation} from '#/components/PostControls/PostMenu/PostMenuItems'
import {useFormatPostStatCount} from '#/components/PostControls/util'
import {useAgeAssurance} from '#/ageAssurance'
import {useAnalytics} from '#/analytics'
import {FeedItemProvider, useFeedFeedbackContext} from '#/features/feedFeedback'
import {
  type ComposeThreadProps,
  type ThreadPostItem,
} from './ComposeThread.types'
import {
  ComposeThreadActions,
  type ThreadActionRequest,
  type ThreadMenu,
} from './ComposeThreadActions'
import {
  getThreadMedia,
  getThreadText,
  threadAction,
  threadRow,
} from './composeThreadModel'

export function ComposeThread(props: ComposeThreadProps) {
  const {i18n, t: l} = useLingui()
  const t = useTheme()
  const {fonts} = useAlf()
  const {height} = useWindowDimensions()
  const ax = useAnalytics()
  const feedFeedback = useFeedFeedbackContext()
  const navigation = useNavigation<NavigationProp>()
  const openLink = useOpenLink()
  const {linkWarningDialogControl} = useGlobalDialogsControlContext()
  const groupChatJoinIntent = useGroupChatJoinIntent()
  const cleanError = useCleanError()
  const hideBottomBarBorder = useHideBottomBarBorderSetter()
  const {primaryLanguage} = useLanguagePrefs()
  const moderationOpts = useModerationOpts()
  const showKnownLikers = ax.features.enabled(
    ax.features.PostThreadKnownLikersEnable,
  )
  const translation = useContext(TranslationContext)
  const {flags: ageFlags, state: ageState} = useAgeAssurance()
  const showViewCount = ax.features.enabled(ax.features.PostViewCountsEnable)
  useFocusEffect(
    useCallback(() => {
      if (props.showReplyPrompt && !props.error) return hideBottomBarBorder()
    }, [hideBottomBarBorder, props.error, props.showReplyPrompt]),
  )
  const ago = useGetTimeAgo()
  const tick = useTickEveryMinute()
  const formatCount = useFormatPostStatCount()
  const {hasSession, currentAccount} = useSession()
  const {data: viewerProfile} = useProfileQuery({did: currentAccount?.did})
  const {footerHeight} = useShellLayout()
  const footerInset = useAnimatedStyle(() => ({
    marginBottom: footerHeight.get(),
  }))
  const [active, setActive] = useState<ThreadMenu | null>(null)
  const [menuOpen, setMenuOpen] = useState(false)
  const [menuItems, setMenuItems] = useState<ThreadAction[]>([])
  const [infoMenu, setInfoMenu] = useState<ThreadAction[] | null>(null)
  const [confirmation, setConfirmation] = useState<PostMenuConfirmation | null>(
    null,
  )
  const [requests, setRequests] = useState<ThreadActionRequest[]>([])
  const requestId = useRef(0)

  const posts = useMemo(
    () =>
      props.items.filter(
        (item): item is ThreadPostItem => item.type === 'threadPost',
      ),
    [props.items],
  )
  const sourcePosts = useMemo(() => posts.map(item => item.value.post), [posts])
  const shadows = usePostShadows(sourcePosts)
  const acquireTranslation = translation?.acquireTranslation
  useFocusEffect(
    useCallback(() => {
      if (!acquireTranslation) return
      const release = sourcePosts.map(post => acquireTranslation(post.uri))
      return () => release.forEach(cleanup => cleanup())
    }, [acquireTranslation, sourcePosts]),
  )
  const postByKey = new Map(
    posts.map((item, index) => [item.key, {item, shadow: shadows[index]}]),
  )
  const itemByKey = new Map(props.items.map(item => [item.key, item]))
  const rows = props.items.flatMap<ThreadRow>(item => {
    if (item.type !== 'threadPost') {
      const row = getAuxiliaryRow(item)
      return row ? [row] : []
    }
    const post = postByKey.get(item.key)?.shadow
    if (!post || typeof post === 'symbol') {
      return [
        threadRow(item.key, 'notice', {
          depth: item.depth,
          notice: l`Post has been deleted`,
        }),
      ]
    }
    const anchor = item.depth === 0
    const author = post.author
    const ui = item.moderation.ui(anchor ? 'contentView' : 'contentList')
    const mediaUi = item.moderation.ui('contentMedia')
    const replyCount = post.replyCount ?? 0
    const likeCount = post.likeCount ?? 0
    const repostCount = post.repostCount ?? 0
    const quoteCount = post.quoteCount ?? 0
    const bookmarkCount = post.bookmarkCount ?? 0
    const isLiked = !!post.viewer?.like
    const isReposted = !!post.viewer?.repost
    const isSaved = !!post.viewer?.bookmarked
    const hidePost = ui.filter || ui.blur || item.isBlurred
    const alreadyRevealed =
      props.showOtherReplies && item.depth > 0 && !ui.noOverride
    const notice = hidePost || ui.alert || ui.inform ? l`Content warning` : ''
    const compactCount = (n: number) => (n ? formatCount(n) : '')
    const controls = [
      threadAction(
        'reply',
        l`Reply (${plural(replyCount, {one: '# reply', other: '# replies'})})`,
        {
          icon: 'reply',
          value: compactCount(replyCount),
          disabled: !!post.viewer?.replyDisabled,
        },
      ),
      threadAction(
        'reposts',
        l`Repost (${plural(repostCount + quoteCount, {one: '# repost', other: '# reposts'})})`,
        {
          icon: 'repost',
          value: compactCount(repostCount + quoteCount),
          selected: isReposted,
        },
      ),
      threadAction(
        'like',
        isLiked
          ? l`Unlike (${plural(likeCount, {one: '# like', other: '# likes'})})`
          : l`Like (${plural(likeCount, {one: '# like', other: '# likes'})})`,
        {
          icon: isLiked ? 'liked' : 'like',
          value: compactCount(likeCount),
          selected: isLiked,
        },
      ),
      threadAction(
        'save',
        isSaved ? l`Remove from saved posts` : l`Add to saved posts`,
        {
          icon: isSaved ? 'saved' : 'save',
          selected: isSaved,
        },
      ),
      threadAction('share', l`Share post`, {icon: 'share'}),
      threadAction('menu', l`Open post options menu`, {icon: 'menu'}),
    ]
    const stats = anchor
      ? [
          ...(repostCount
            ? [
                threadAction(
                  'reposted-by',
                  l`${formatCount(repostCount)} ${plural(repostCount, {one: 'repost', other: 'reposts'})}`,
                  {value: formatCount(repostCount)},
                ),
              ]
            : []),
          ...(quoteCount && !post.viewer?.embeddingDisabled
            ? [
                threadAction(
                  'quotes',
                  l`${formatCount(quoteCount)} ${plural(quoteCount, {one: 'quote', other: 'quotes'})}`,
                  {value: formatCount(quoteCount)},
                ),
              ]
            : []),
          ...(likeCount
            ? [
                threadAction(
                  'liked-by',
                  l`${formatCount(likeCount)} ${plural(likeCount, {one: 'like', other: 'likes'})}`,
                  {value: formatCount(likeCount)},
                ),
              ]
            : []),
          ...(bookmarkCount
            ? [
                threadAction(
                  'saves',
                  l`${formatCount(bookmarkCount)} ${plural(bookmarkCount, {one: 'save', other: 'saves'})}`,
                  {value: formatCount(bookmarkCount), disabled: true},
                ),
              ]
            : []),
        ]
      : []
    const canReveal = !ui.noOverride
    const likers =
      anchor && showKnownLikers && moderationOpts
        ? (post.viewer?.knownLikers?.actors ?? [])
            .flatMap(actor => {
              const moderation = moderateProfile(actor, moderationOpts)
              if (moderation.ui('profileList').filter) return []
              const avatar = moderation.ui('avatar')
              return [
                {
                  url:
                    avatar.blur || avatar.filter
                      ? null
                      : (actor.avatar ?? null),
                  name: sanitizeDisplayName(
                    actor.displayName || actor.handle,
                    moderation.ui('displayName'),
                  ),
                  href: makeProfileLink(actor),
                },
              ]
            })
            .slice(0, 3)
        : []
    const [first, second] = likers
    // Keep profile links intact when translations reorder the two names.
    const firstName = '\uE000'
    const secondName = '\uE001'
    const likerText = first
      ? (second
          ? l`Liked by ${firstName} and ${secondName}`
          : l`Liked by ${firstName}`
        )
          .split(/([\uE000\uE001])/)
          .filter(Boolean)
          .map(text => {
            if (text === firstName)
              return {text: first.name, target: first.href}
            if (text === secondName && second)
              return {text: second.name, target: second.href}
            return {text, target: null}
          })
      : []
    const isMediaProtected = mediaUi.filter || mediaUi.blur
    const translated = translation?.translationState[post.uri]
    const translateAction =
      translated?.status === 'loading'
        ? threadAction('translate', l`Translating…`, {disabled: true})
        : translated?.status === 'success'
          ? threadAction('translate', l`Hide translation`)
          : translated?.status === 'error'
            ? threadAction('translate', l`Retry translation`)
            : anchor && !isPostInLanguage(post, [primaryLanguage])
              ? threadAction('translate', l`Translate`)
              : null
    const {opThreadPostIndex: index, opThreadPostCount: count} = item.value
    const postNumber =
      index && count && index > 0 && index <= count ? `${index}/${count}` : ''
    const settings = threadgateViewToAllowUISetting(post.threadgate)
    const isOwner = currentAccount?.did === post.author.did
    const anyoneCanReply = settings[0]?.type === 'everybody'
    const dateActions = []
    if (
      anchor &&
      !item.value.post.record.reply &&
      (isOwner || !anyoneCanReply)
    ) {
      dateActions.push(
        threadAction(
          'replyPolicy',
          anyoneCanReply
            ? l`Anyone can reply`
            : settings[0]?.type === 'nobody'
              ? l`Replies disabled`
              : l`Some can reply`,
        ),
      )
    }
    const views = post.viewCount ?? 0
    if (
      anchor &&
      isOwner &&
      showViewCount &&
      !ageState.isLoading &&
      ageFlags.hasDeclaredAge &&
      !ageFlags.isDeclaredUnderAdultAge &&
      Number.isSafeInteger(views) &&
      views >= 100
    ) {
      dateActions.unshift(threadAction('views', l`${formatCount(views)} views`))
    }
    const allowReveal = !hidePost || !ui.noOverride
    const avatarModeration = item.moderation.ui('avatar')
    const blocking =
      author.viewer?.blocking ||
      author.viewer?.blockingByList ||
      author.viewer?.blockedBy
    const onlyFollowersCanReply = props.threadgateRecord?.allow?.some(
      rule => rule.$type === 'app.bsky.feed.threadgate#followerRule',
    )
    return [
      threadRow(item.key, 'post', {
        depth: item.depth,
        author: sanitizeDisplayName(
          author.displayName || sanitizeHandle(author.handle),
          item.moderation.ui('displayName'),
        ),
        handle: sanitizeHandle(author.handle, '@'),
        avatar:
          avatarModeration.blur || avatarModeration.filter
            ? null
            : (author.avatar ?? null),
        verification:
          author.verification?.trustedVerifierStatus === 'valid'
            ? 'verifier'
            : author.verification?.verifiedStatus === 'valid'
              ? 'verified'
              : '',
        timestamp: anchor
          ? niceDate(i18n, post.indexedAt, 'dot separated')
          : ago(post.indexedAt, tick),
        text: allowReveal ? getThreadText(item.value.post.record) : [],
        media:
          allowReveal && (!isMediaProtected || !mediaUi.noOverride)
            ? getThreadMedia(post.embed, l`Post unavailable`, moderationOpts)
            : [],
        controls,
        stats,
        knownLikers: first
          ? {
              avatars: likers.map(({url}) => ({url})),
              label: likerText.map(({text}) => text).join(''),
              text: likerText,
            }
          : null,
        follow:
          anchor &&
          hasSession &&
          author.did !== currentAccount?.did &&
          !author.viewer?.following &&
          !blocking &&
          !onlyFollowersCanReply
            ? threadAction(
                'follow',
                author.viewer?.followedBy ? l`Follow back` : l`Follow`,
              )
            : null,
        parentLine: anchor
          ? !!item.value.post.record.reply
          : item.ui.showParentReplyLine,
        childLine:
          !anchor &&
          (item.ui.showChildReplyLine || item.ui.precedesChildReadMore),
        indent: item.ui.indent,
        notice,
        hideContent: hidePost && !alreadyRevealed,
        canReveal: hidePost && canReveal && !alreadyRevealed,
        mediaNotice: post.embed && isMediaProtected ? l`Content warning` : '',
        canRevealMedia: !mediaUi.noOverride,
        postNumber,
        translation:
          translated?.status === 'success'
            ? translated.translatedText
            : translated?.status === 'error'
              ? translated.message
              : '',
        translateAction,
        dateActions,
      }),
    ]
  })

  function getAuxiliaryRow(
    item: Exclude<ThreadItem, ThreadPostItem>,
  ): ThreadRow | undefined {
    switch (item.type) {
      case 'skeleton':
        return item.item !== 'replyComposer'
          ? threadRow(item.key, 'skeleton', {
              depth: item.item === 'anchor' ? 0 : 1,
            })
          : undefined
      case 'threadPostBlocked':
        return threadRow(item.key, 'notice', {
          depth: item.depth,
          notice: l`Post blocked`,
        })
      case 'threadPostNotFound':
        return threadRow(item.key, 'notice', {
          depth: item.depth,
          notice: l`Post not found`,
        })
      case 'threadPostNoUnauthenticated':
        return threadRow(item.key, 'notice', {
          depth: item.depth,
          notice: l`This author has chosen to make their posts visible only to people who are signed in.`,
        })
      case 'readMore':
        return threadRow(item.key, 'action', {
          depth: item.depth,
          notice: l`Read more replies`,
        })
      case 'readMoreUp':
        return threadRow(item.key, 'action', {
          depth: -1,
          notice: l`Continue thread`,
        })
      case 'showOtherReplies':
        return threadRow(item.key, 'action', {notice: l`Show other replies`})
      case 'replyComposer':
        return undefined
    }
  }

  const threadOptions = [
    threadAction('', l`Show replies as`),
    threadAction('view/linear', l`Linear`, {selected: props.view === 'linear'}),
    threadAction('view/tree', l`Threaded`, {selected: props.view === 'tree'}),
    threadAction('', l`Reply sorting`),
    threadAction('sort/top', l`Top replies first`, {
      selected: props.sort === 'top',
    }),
    threadAction('sort/oldest', l`Oldest replies first`, {
      selected: props.sort === 'oldest',
    }),
    threadAction('sort/newest', l`Newest replies first`, {
      selected: props.sort === 'newest',
    }),
    threadAction('classic', l`Use classic post view`),
  ]

  function goToTarget(
    target: string | null | undefined,
    shouldProxy = false,
    displayText?: string,
  ) {
    if (!target) return
    const href = convertBskyAppUrlIfNeeded(sanitizeUrl(target))
    const chatInviteCode = getChatInviteCodeFromUrl(href)
    if (chatInviteCode) {
      groupChatJoinIntent(chatInviteCode, href)
    } else if (href.startsWith('/') && !href.startsWith('//')) {
      const action = getNavigationActionFromPath(href)
      if (action) navigation.dispatch(action)
    } else if (/^https?:\/\//i.test(href)) {
      if (displayText && linkRequiresWarning(href, displayText)) {
        linkWarningDialogControl.open({displayText, href})
      } else {
        void openLink(href, undefined, shouldProxy)
      }
    }
  }

  function onAction(id: string, key: string) {
    if (id === 'confirm' || id === 'cancelConfirmation') {
      setConfirmation(null)
      if (id === 'confirm') confirmation?.onConfirm()
      return
    }
    if (id.startsWith('sort/')) {
      props.setSort(id.slice(5))
      return
    }
    if (id === 'view/linear' || id === 'view/tree') {
      props.setView(id === 'view/linear' ? 'linear' : 'tree')
      return
    }
    if (id === 'back') {
      if (navigation.canGoBack()) navigation.goBack()
      else
        navigation.dispatch(
          getHomeNavigationAction(navigation.getState(), 'navigate'),
        )
      return
    }
    if (id === 'options') {
      ax.metric('thread:click:headerMenuOpen', {})
      return
    }
    if (id === 'classic') {
      props.onClassic()
      return
    }
    if (id === 'retry') {
      props.retry()
      return
    }
    if (id === 'compose') {
      props.onReply()
      return
    }
    if (id === 'closeMenu') {
      setMenuOpen(false)
      setInfoMenu(null)
      return
    }
    if (id === 'row') {
      const item = itemByKey.get(key)
      if (item?.type === 'showOtherReplies') item.onPress()
      if (item?.type === 'readMore' || item?.type === 'readMoreUp')
        goToTarget(item.href)
      return
    }
    const entry = postByKey.get(key)
    if (!entry || typeof entry.shadow === 'symbol') return
    const {item, shadow: post} = entry
    const feedDescriptor = feedFeedback.feedDescriptor
    if (id === 'visible') {
      if (item.depth !== 0) props.onPostVisible(post)
      return
    }
    if (id === 'author' || id === 'media' || id.startsWith('embed/')) {
      ax.metric(
        id === 'author' ? 'post:clickthroughAuthor' : 'post:clickthroughEmbed',
        {
          uri: post.uri,
          authorDid: post.author.did,
          logContext: 'PostThreadItem',
          feedDescriptor,
        },
      )
      if (item.depth === 0 && props.anchorFeedItem) {
        const anchor = props.anchorFeedItem
        feedFeedback.sendInteraction({
          item: anchor.uri,
          event:
            id === 'author'
              ? 'app.bsky.feed.defs#clickthroughAuthor'
              : 'app.bsky.feed.defs#clickthroughEmbed',
          feedContext: anchor.feedContext,
          reqId: anchor.reqId,
        })
      }
    }
    if (id === 'media') return
    if (id === 'author') {
      navigation.push('Profile', {name: post.author.did})
      return
    }
    if (id === 'post') {
      navigation.push('PostThread', {
        name: post.author.did,
        rkey: new AtUri(post.uri).rkey,
      })
      return
    }
    if (id.startsWith('facet/')) {
      const facet = getThreadText(item.value.post.record)[Number(id.slice(6))]
      goToTarget(facet?.target, true, facet?.text)
      return
    }
    if (id.startsWith('embed/')) {
      const media = rows.find(row => row.key === key)?.media
      const cards = media?.filter(value => value.kind !== 'image')
      goToTarget(cards?.[Number(id.slice(6))]?.target, true)
      return
    }
    if (id.startsWith('known-liker/')) {
      const liker = rows.find(row => row.key === key)?.knownLikers?.text[
        Number(id.slice('known-liker/'.length))
      ]
      goToTarget(liker?.target ?? undefined)
      return
    }
    if (id === 'liked-by' || id === 'known-likers') {
      ax.metric('post:likedBy:click', {})
    }
    if (
      id === 'liked-by' ||
      id === 'known-likers' ||
      id === 'reposted-by' ||
      id === 'quotes'
    ) {
      goToTarget(
        makeProfileLink(
          post.author,
          'post',
          new AtUri(post.uri).rkey,
          id === 'known-likers' ? 'liked-by' : id,
        ),
      )
      return
    }
    if (id === 'translate') {
      if (translation?.translationState[post.uri]?.status === 'success') {
        translation.clearTranslation(post.uri)
      } else {
        void translation?.translate(
          {
            text: item.value.post.record.text,
            expectedTargetLanguage: primaryLanguage,
            possibleSourceLanguages: getPostLanguageTags(post),
          },
          {key: post.uri},
        )
      }
      return
    }
    if (id === 'views') {
      setInfoMenu([
        threadAction(
          '',
          l`This view count estimates how often your post was seen in Bluesky’s apps. Only you can see this number.`,
        ),
        threadAction('closeMenu', l`Close`),
      ])
      setActive({mode: 'info', key})
      setMenuOpen(true)
      return
    }
    if (id === 'replyPolicy') {
      const settings = threadgateViewToAllowUISetting(post.threadgate)
      const entries = settings.map(rule => {
        switch (rule.type) {
          case 'everybody':
            return threadAction('', l`Everybody can reply to this post.`)
          case 'nobody':
            return threadAction('', l`Replies to this post are disabled.`)
          case 'followers':
            return threadAction(
              '',
              l`People who follow this account can reply.`,
            )
          case 'following':
            return threadAction('', l`People this account follows can reply.`)
          case 'mention':
            return threadAction('', l`Mentioned users can reply.`)
          case 'list':
            return threadAction(
              `list/${rule.list}`,
              l`View the list of people who can reply`,
            )
        }
      })
      setInfoMenu([
        threadAction('', l`Who can interact with this post?`),
        ...entries,
        ...(post.viewer?.embeddingDisabled
          ? [threadAction('', l`No one but the author can quote this post.`)]
          : []),
        ...(currentAccount?.did === post.author.did
          ? [threadAction('editInteractions', l`Edit interaction settings`)]
          : []),
        threadAction('closeMenu', l`Close`),
      ])
      setActive({mode: 'info', key})
      setMenuOpen(true)
      return
    }
    if (id.startsWith('list/')) {
      const uri = new AtUri(id.slice(5))
      setInfoMenu(null)
      setMenuOpen(false)
      goToTarget(makeListLink(uri.host, uri.rkey))
      return
    }
    if (id === 'menu' || id === 'reposts' || id === 'share') {
      setMenuItems([])
      setInfoMenu(null)
      setActive({mode: id, key})
      setMenuOpen(true)
      return
    }
    const serial = ++requestId.current
    setMenuOpen(false)
    setInfoMenu(null)
    if (active?.key !== key) setActive({mode: 'action', key})
    setRequests(current => [...current, {id, key, serial}])
  }

  function onMenu(options: ThreadAction[]) {
    setMenuItems(current =>
      current.length === options.length &&
      current.every(
        (item, index) =>
          JSON.stringify(item) === JSON.stringify(options[index]),
      )
        ? current
        : options,
    )
  }

  const request = requests[0] ?? null
  const actionsKey = request?.key ?? active?.key
  const actionsItem = actionsKey ? postByKey.get(actionsKey)?.item : undefined
  const title = props.error
    ? props.error.message.startsWith('Post not found')
      ? l`Post not found`
      : l`Error loading post`
    : ''
  const errorMessage =
    props.error && props.error.message.startsWith('Post not found')
      ? cleanError(props.error).clean || cleanError(props.error).raw
      : l`Something went wrong. Please try again in a moment.`

  return (
    <Animated.View style={[a.flex_1, footerInset]}>
      <PostThreadContent
        testID="composePostThread"
        style={a.flex_1}
        appearance={{
          foreground: argb(t.atoms.text.color),
          muted: argb(t.atoms.text_contrast_medium.color),
          controls: argb(t.palette.contrast_500),
          background: argb(t.atoms.bg.backgroundColor),
          border: argb(t.atoms.border_contrast_low.borderColor),
          surface: argb(t.atoms.bg_contrast_25.backgroundColor),
          primary: argb(t.atoms.text_link.color),
          like: argb(t.palette.pink),
          repost: argb(t.palette.positive_500),
          negative: argb(t.palette.negative_500),
          textScale: fonts.scaleMultiplier,
          useInter: fonts.family === 'theme',
        }}
        screen={{
          title: l({message: 'Post', context: 'description'}),
          backLabel: l`Go back`,
          optionsLabel: l`Thread options`,
          showLabel: l`Show`,
          hideLabel: l`Hide`,
          closeLabel: l`Close`,
          imageLabel: l`Image`,
          altLabel: l`ALT`,
          showMoreLabel: l`Show more`,
          replyLabel: l`Write your reply`,
          replyAvatar: viewerProfile?.avatar ?? null,
          errorTitle: title,
          errorMessage:
            errorMessage ||
            l`Something went wrong. Please try again in a moment.`,
          retryLabel: l`Retry`,
          rows,
          options: threadOptions,
          activeMenu: infoMenu ?? menuItems,
          menuKey: menuOpen ? (active?.key ?? '') : '',
          confirmation: confirmation
            ? {
                title: confirmation.title,
                description: confirmation.description,
                confirmLabel: confirmation.confirmButtonCta,
                cancelLabel: l`Cancel`,
                destructive: confirmation.confirmButtonColor === 'negative',
              }
            : null,
          showReplyPrompt: props.showReplyPrompt && !props.error,
          tree: props.view === 'tree',
          anchorSpace:
            rows[0]?.depth < 0 ? Math.max(0, Math.round(height - 200)) : 0,
        }}
        onAction={onAction}
      />
      {actionsItem ? (
        <FeedItemProvider
          value={actionsItem.depth === 0 ? props.anchorFeedItem : undefined}>
          <ComposeThreadActions
            key={actionsItem.key}
            item={actionsItem}
            menu={active?.key === actionsItem.key ? active : null}
            request={request}
            onMenu={onMenu}
            onConfirmation={setConfirmation}
            onCompleted={serial =>
              setRequests(current =>
                current.filter(value => value.serial !== serial),
              )
            }
            onReplySuccess={props.onReplySuccess}
            threadgateRecord={props.threadgateRecord}
          />
        </FeedItemProvider>
      ) : null}
    </Animated.View>
  )
}

function argb(color: ColorValue) {
  const value = processColor(color)
  return typeof value === 'number' ? value : 0
}
